package com.dosyam.app.core.ops

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import com.dosyam.app.core.util.uniqueName
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.Charset
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

object ZipOps {
    private const val BUF = 256 * 1024

    /** [sources]'ı [target] ZIP'ine yazar; klasörler kendi adlarıyla girer. Hata/iptalde yarım ZIP silinir. */
    fun zip(sources: List<File>, target: File, onBytes: (Long) -> Unit, cancelled: () -> Boolean) {
        var done = 0L
        // CREATE_NEW: hedef bu arada oluşmuşsa üzerine yazma, hata ver (var olan dosya silinmez).
        val stream = Files.newOutputStream(target.toPath(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
        try {
            ZipOutputStream(stream.buffered(BUF)).use { out ->
                for (src in sources) {
                    val base = src.parentFile ?: throw IOException(str(R.string.err_bad_source, src.path))
                    src.walkTopDown().forEach { f ->
                        if (cancelled()) throw OperationCancelledException()
                        val rel = f.relativeTo(base).invariantSeparatorsPath
                        if (f.isDirectory) {
                            out.putNextEntry(ZipEntry("$rel/").apply { time = f.lastModified() })
                            out.closeEntry()
                        } else {
                            out.putNextEntry(ZipEntry(rel).apply { time = f.lastModified() })
                            f.inputStream().use { input -> done = pump(input, out, done, onBytes, cancelled) }
                            out.closeEntry()
                        }
                    }
                }
            }
        } catch (e: Throwable) {
            target.delete()
            throw e
        }
    }

    /** ZIP'i [destDir] içinde ZIP'in adını taşıyan yeni bir klasöre çıkarır ve o klasörü döndürür. */
    fun unzip(zipFile: File, destDir: File, onBytes: (Long) -> Unit, cancelled: () -> Boolean): File {
        val baseName = zipFile.name.substringBeforeLast('.', zipFile.name)
        val folder = File(destDir, uniqueName(baseName, true) { File(destDir, it).exists() })
        if (!folder.mkdirs()) throw IOException(str(R.string.err_mkdir, folder.name))
        val root = folder.canonicalPath + File.separator
        var done = 0L
        try {
            openWithBestCharset(zipFile).use { zip ->
                for (entry in zip.entries()) {
                    if (cancelled()) throw OperationCancelledException()
                    val out = File(folder, entry.name.replace('\\', '/'))
                    // Zip-slip: klasörün dışına çıkan girdileri atla.
                    if (!(out.canonicalPath + File.separator).startsWith(root)) continue
                    if (entry.isDirectory) {
                        out.mkdirs()
                        continue
                    }
                    out.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        out.outputStream().buffered(BUF).use { o -> done = pump(input, o, done, onBytes, cancelled) }
                    }
                    if (entry.time > 0) out.setLastModified(entry.time)
                }
            }
        } catch (e: Throwable) {
            folder.deleteRecursively()
            throw e
        }
        return folder
    }

    fun uncompressedSize(zipFile: File): Long =
        openWithBestCharset(zipFile).use { z -> z.entries().asSequence().sumOf { maxOf(it.size, 0L) } }

    /**
     * Önce UTF-8; adlar çözülemiyorsa (istisna ya da '�'), Türkçe Windows ZIP'leri için IBM857,
     * o da yoksa IBM437 denenir.
     */
    private fun openWithBestCharset(file: File): ZipFile {
        val utf8 = try {
            ZipFile(file, Charsets.UTF_8)
        } catch (e: ZipException) {
            null
        }
        if (utf8 != null) {
            val ok = try {
                utf8.entries().asSequence().none { it.name.contains('�') }
            } catch (e: IllegalArgumentException) {
                false
            }
            if (ok) return utf8
            utf8.close()
        }
        val legacy = listOf("IBM857", "IBM437", "ISO-8859-1").first { Charset.isSupported(it) }
        return ZipFile(file, Charset.forName(legacy))
    }

    private fun pump(input: InputStream, out: OutputStream, start: Long, onBytes: (Long) -> Unit, cancelled: () -> Boolean): Long {
        val buf = ByteArray(BUF)
        var done = start
        while (true) {
            if (cancelled()) throw OperationCancelledException()
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            done += n
            onBytes(done)
        }
        return done
    }
}
