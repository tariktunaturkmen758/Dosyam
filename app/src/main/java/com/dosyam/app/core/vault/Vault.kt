package com.dosyam.app.core.vault

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import com.dosyam.app.core.model.FileKind
import com.dosyam.app.core.model.fileKindOf
import com.dosyam.app.core.ops.OperationCancelledException
import com.dosyam.app.core.util.uniqueName
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.Base64
import java.util.Properties

data class VaultItem(
    val id: String,
    val name: String,
    val originalPath: String,
    val size: Long,
    val lastModified: Long,
    val addedAt: Long,
    val hasThumbnail: Boolean,
) {
    val kind: FileKind get() = fileKindOf(name, false)
}

/**
 * Şifreli kasa: [dir] içinde (paylaşılan depolama → uygulama kaldırılsa da kalır).
 * `kasa.properties` PIN'le sarılmış ana anahtarı tutar; her öğe `<id>.dat` (içerik), `<id>.meta`, varsa `<id>.thumb`.
 * [thumbnailer] resim/video için küçük JPEG üretir (Android'de); testlerde yok.
 */
class Vault(
    val dir: File,
    private val thumbnailer: (File) -> ByteArray? = { null },
    private val iterations: Int = DEFAULT_ITERATIONS,
) {
    private val header get() = File(dir, HEADER)

    fun isSetUp(): Boolean = header.isFile

    /** Kasayı ilk kez kurar ve açık oturumu döndürür. */
    fun setUp(pin: String): VaultKey {
        if (isSetUp()) throw IOException(str(R.string.vault_err_exists))
        ensureDir()
        val master = VaultCrypto.randomBytes(32)
        writeHeader(pin, master)
        return VaultKey(master)
    }

    /**
     * PIN doğruysa oturum, değilse null. Kasa daha az turla kurulmuşsa (eski sürüm) anahtar bu PIN'le güncel tur
     * sayısıyla yeniden sarılır: kasa dosyaları paylaşılan depolamada, PIN çevrimdışı denenebilir.
     */
    fun unlock(pin: String): VaultKey? {
        val p = readHeader()
        val salt = p.bytes("salt")
        val stored = p.getProperty("iterations").toInt()
        val kek = VaultCrypto.deriveKek(pin, salt, stored)
        val key = VaultCrypto.open(kek, p.bytes("wrappedKey"), AAD_HEADER)?.let(::VaultKey) ?: return null
        if (stored < iterations) runCatching { writeHeader(pin, key.bytes) }
        return key
    }

    /** Başlıktaki tur sayısı (test ve tanı için). */
    fun storedIterations(): Int = readHeader().getProperty("iterations").toInt()

    fun changePin(key: VaultKey, newPin: String) = writeHeader(newPin, key.bytes)

    /** Parmak iziyle gelen anahtar bu kasanın mı? (Kasa silinip yeniden kurulduysa eski anahtar reddedilir.) */
    fun accepts(key: VaultKey): Boolean =
        runCatching { VaultCrypto.open(key.bytes, readHeader().bytes("check"), AAD_CHECK) != null }.getOrDefault(false)

    /**
     * [file]'ı şifreleyip kasaya koyar, doğrular, sonra asıl dosyayı siler. Hata/iptalde asıl dosya yerinde kalır.
     * [onBytes] bu dosyada şifrelenen bayt sayısını alır.
     */
    fun add(key: VaultKey, file: File, now: Long = System.currentTimeMillis(), onBytes: (Long) -> Unit = {}, cancelled: () -> Boolean = { false }): VaultItem {
        if (!file.isFile) throw IOException(str(R.string.err_file_missing, file.name))
        ensureDir()
        var id: String
        do id = newId() while (File(dir, "$id.dat").exists())
        val dat = File(dir, "$id.dat")
        val meta = File(dir, "$id.meta")
        val thumb = File(dir, "$id.thumb")
        try {
            file.inputStream().use { input ->
                key.streaming.newEncryptingStream(dat.outputStream(), id.toByteArray()).use { out ->
                    val buf = ByteArray(256 * 1024)
                    var done = 0L
                    while (true) {
                        if (cancelled()) throw OperationCancelledException()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        onBytes(done)
                    }
                }
            }
            if (decryptedLength(key, id) != file.length()) throw IOException(str(R.string.vault_err_verify, file.name))
            val thumbBytes = runCatching { thumbnailer(file) }.getOrNull()
            thumbBytes?.let { thumb.writeBytes(VaultCrypto.seal(key.bytes, it, aad("thumb", id))) }
            val item = VaultItem(id, file.name, file.path, file.length(), file.lastModified(), now, thumbBytes != null)
            meta.writeBytes(VaultCrypto.seal(key.bytes, encodeMeta(item), aad("meta", id)))
            if (!file.delete()) {
                delete(item)
                throw IOException(str(R.string.vault_err_delete_original, file.name))
            }
            return item
        } catch (e: Throwable) {
            dat.delete(); meta.delete(); thumb.delete()
            throw e
        }
    }

    /** Okunabilen öğeler, en son eklenen üstte. Başka anahtarla yazılmış ya da bozuk olanlar atlanır. */
    fun list(key: VaultKey): List<VaultItem> =
        dir.listFiles { f -> f.name.endsWith(".meta") }.orEmpty().mapNotNull { m ->
            val id = m.name.removeSuffix(".meta")
            if (!File(dir, "$id.dat").isFile) return@mapNotNull null
            runCatching { VaultCrypto.open(key.bytes, m.readBytes(), aad("meta", id))?.let { decodeMeta(id, it) } }.getOrNull()
        }.sortedByDescending { it.addedAt }

    fun thumbnail(key: VaultKey, item: VaultItem): ByteArray? {
        val f = File(dir, "${item.id}.thumb")
        if (!f.isFile) return null
        return runCatching { VaultCrypto.open(key.bytes, f.readBytes(), aad("thumb", item.id)) }.getOrNull()
    }

    /** Öğeyi [target] dosyasına çözer. Bozuksa ya da yarıda kalırsa [target] silinir. */
    fun decryptTo(key: VaultKey, item: VaultItem, target: File, onBytes: (Long) -> Unit = {}, cancelled: () -> Boolean = { false }) {
        try {
            key.streaming.newDecryptingStream(File(dir, "${item.id}.dat").inputStream(), item.id.toByteArray()).use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(256 * 1024)
                    var done = 0L
                    while (true) {
                        if (cancelled()) throw OperationCancelledException()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        onBytes(done)
                    }
                }
            }
        } catch (e: Throwable) {
            target.delete()
            if (e is OperationCancelledException) throw e
            throw IOException(str(R.string.vault_err_decrypt, item.name), e)
        }
        target.setLastModified(item.lastModified)
    }

    /** Öğeyi eski yerine (ad alınmışsa numaralı) çıkarır ve kasadan siler. Eski klasör yoksa oluşturulur. */
    fun restore(key: VaultKey, item: VaultItem, fallbackDir: File, onBytes: (Long) -> Unit = {}, cancelled: () -> Boolean = { false }): File {
        val original = File(item.originalPath)
        val parent = original.parentFile?.takeIf { it.isDirectory || it.mkdirs() } ?: fallbackDir.also { it.mkdirs() }
        val target = File(parent, uniqueName(item.name, false) { File(parent, it).exists() })
        decryptTo(key, item, target, onBytes, cancelled)
        delete(item)
        return target
    }

    fun delete(item: VaultItem) {
        val dat = File(dir, "${item.id}.dat")
        if (dat.exists() && !dat.delete()) throw IOException(str(R.string.err_delete, item.name))
        File(dir, "${item.id}.meta").delete()
        File(dir, "${item.id}.thumb").delete()
    }

    private fun decryptedLength(key: VaultKey, id: String): Long =
        key.streaming.newDecryptingStream(File(dir, "$id.dat").inputStream(), id.toByteArray()).use { input ->
            val buf = ByteArray(256 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
            }
            total
        }

    private fun ensureDir() {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException(str(R.string.vault_err_dir))
        File(dir, ".nomedia").let { if (!it.exists()) it.createNewFile() }
    }

    private fun writeHeader(pin: String, master: ByteArray) {
        val salt = VaultCrypto.randomBytes(16)
        val kek = VaultCrypto.deriveKek(pin, salt, iterations)
        val p = Properties()
        p["version"] = "1"
        p["iterations"] = iterations.toString()
        p["salt"] = b64(salt)
        p["wrappedKey"] = b64(VaultCrypto.seal(kek, master, AAD_HEADER))
        p["check"] = b64(VaultCrypto.seal(master, AAD_CHECK, AAD_CHECK))
        // Önce yanına yaz, sonra yerine taşı: yarıda kalan yazma eski PIN'i bozmasın.
        val tmp = File(dir, "$HEADER.tmp")
        tmp.writer(Charsets.UTF_8).use { p.store(it, null) }
        if (!tmp.renameTo(header)) {
            if (!(header.delete() && tmp.renameTo(header))) throw IOException(str(R.string.vault_err_write_header))
        }
    }

    private fun readHeader(): Properties =
        Properties().apply { header.reader(Charsets.UTF_8).use { load(it) } }

    private fun encodeMeta(item: VaultItem): ByteArray {
        val p = Properties()
        p["name"] = item.name
        p["originalPath"] = item.originalPath
        p["size"] = item.size.toString()
        p["lastModified"] = item.lastModified.toString()
        p["addedAt"] = item.addedAt.toString()
        p["thumb"] = item.hasThumbnail.toString()
        return ByteArrayOutputStream().also { out -> out.writer(Charsets.UTF_8).use { p.store(it, null) } }.toByteArray()
    }

    private fun decodeMeta(id: String, bytes: ByteArray): VaultItem {
        val p = Properties().apply { ByteArrayInputStream(bytes).reader(Charsets.UTF_8).use { load(it) } }
        return VaultItem(
            id = id,
            name = p.getProperty("name"),
            originalPath = p.getProperty("originalPath"),
            size = p.getProperty("size").toLong(),
            lastModified = p.getProperty("lastModified").toLong(),
            addedAt = p.getProperty("addedAt").toLong(),
            hasThumbnail = p.getProperty("thumb").toBoolean(),
        )
    }

    private fun Properties.bytes(name: String): ByteArray =
        Base64.getDecoder().decode(getProperty(name) ?: throw IOException(str(R.string.vault_err_header)))

    private fun b64(b: ByteArray) = Base64.getEncoder().encodeToString(b)

    private fun newId(): String = VaultCrypto.randomBytes(12).joinToString("") { "%02x".format(it) }

    private fun aad(kind: String, id: String) = "$kind:$id".toByteArray()

    companion object {
        const val DIR_NAME = ".Dosyam_Kasa"
        const val HEADER = "kasa.properties"
        /**
         * PBKDF2-HMAC-SHA256 tur sayısı. v0.9.7'ye kadar 150 000'di (telefonda ~1 sn); açılışta yükseltilir.
         * OWASP 600 000 öneriyor ama telefonda 3,6 sn sürdü; 300 000 (~1,8 sn) seçildi. Parmak izi bu yolu kullanmaz.
         */
        const val DEFAULT_ITERATIONS = 300_000
        private val AAD_HEADER = "dosyam-kasa-v1".toByteArray()
        private val AAD_CHECK = "dosyam-kasa-anahtar".toByteArray()
    }
}
