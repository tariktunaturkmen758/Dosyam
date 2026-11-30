package com.dosyam.app.core.ops

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import com.dosyam.app.core.util.formatSize
import com.dosyam.app.core.util.uniqueName
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

/**
 * Tek bir dosyanın baytlarını kopyalar. [onBytes] bu dosyada o ana kadar kopyalanan toplamı alır.
 * [sync] true ise dönmeden önce hedef diske yazdırılır (fsync) — kaynak hemen silinecekse gerekir.
 */
fun interface ByteCopier {
    fun copy(src: File, dst: File, onBytes: (Long) -> Unit, cancelled: () -> Boolean, sync: Boolean)
}

class OperationCancelledException : Exception(str(R.string.op_cancelled))

/** Saf JVM kopyalayıcı: FileChannel.transferTo ile 8 MB dilimler. */
class ChannelCopier(private val chunk: Long = 8L shl 20) : ByteCopier {
    override fun copy(src: File, dst: File, onBytes: (Long) -> Unit, cancelled: () -> Boolean, sync: Boolean) {
        FileInputStream(src).channel.use { input ->
            FileOutputStream(dst).channel.use { output ->
                val size = input.size()
                var pos = 0L
                while (pos < size) {
                    if (cancelled()) throw OperationCancelledException()
                    val n = input.transferTo(pos, minOf(chunk, size - pos), output)
                    if (n <= 0) break
                    pos += n
                    onBytes(pos)
                }
                if (sync) output.force(true)
            }
        }
    }
}

enum class ConflictResolution { REPLACE, SKIP, KEEP_BOTH }

data class ConflictDecision(val resolution: ConflictResolution, val applyToAll: Boolean = false)

data class OpProgress(
    val bytesDone: Long,
    val totalBytes: Long,
    val filesDone: Int,
    val totalFiles: Int,
    val currentName: String,
)

data class OpFailure(val path: String, val reason: String)

/** [touched]: medya taraması için oluşturulan ve silinen yollar. */
data class OpResult(
    val done: Int,
    val skipped: Int,
    val failures: List<OpFailure>,
    val cancelled: Boolean,
    val touched: List<File>,
)

class CopyEngine(
    private val copier: ByteCopier,
    private val freeSpace: (File) -> Long = { it.usableSpace },
    private val rename: (File, File) -> Boolean = { from, to -> from.renameTo(to) },
) {
    suspend fun copy(
        sources: List<File>,
        destDir: File,
        cancelled: () -> Boolean,
        onConflict: suspend (existing: File) -> ConflictDecision,
        onProgress: (OpProgress) -> Unit,
    ): OpResult = run(sources, destDir, isMove = false, cancelled, onConflict, onProgress)

    suspend fun move(
        sources: List<File>,
        destDir: File,
        cancelled: () -> Boolean,
        onConflict: suspend (existing: File) -> ConflictDecision,
        onProgress: (OpProgress) -> Unit,
    ): OpResult = run(sources, destDir, isMove = true, cancelled, onConflict, onProgress)

    private class Ctx(
        val cancelled: () -> Boolean,
        val onProgress: (OpProgress) -> Unit,
        val totalBytes: Long,
        val totalFiles: Int,
    ) {
        var bytesDone = 0L
        var filesDone = 0
        val touched = ArrayList<File>()

        fun emit(name: String, inFlight: Long = 0) =
            onProgress(OpProgress(bytesDone + inFlight, totalBytes, filesDone, totalFiles, name))

        fun checkCancel() {
            if (cancelled()) throw OperationCancelledException()
        }
    }

    private suspend fun run(
        sources: List<File>,
        destDir: File,
        isMove: Boolean,
        cancelled: () -> Boolean,
        onConflict: suspend (File) -> ConflictDecision,
        onProgress: (OpProgress) -> Unit,
    ): OpResult {
        val failures = ArrayList<OpFailure>()
        var done = 0
        var skipped = 0
        val valid = ArrayList<File>()
        for (s in sources) {
            when {
                !s.exists() -> failures += OpFailure(s.path, str(R.string.err_source_missing))
                s.isDirectory && isSelfOrAncestor(s, destDir) -> failures += OpFailure(s.path, str(R.string.err_copy_into_self))
                isMove && sameDir(s.parentFile, destDir) -> skipped++
                else -> valid += s
            }
        }

        val (totalBytes, totalFiles) = measure(valid)
        if (!isMove) {
            val free = freeSpace(destDir)
            if (totalBytes > free) {
                failures += OpFailure(destDir.path, noSpace(totalBytes, free))
                return OpResult(0, skipped, failures, false, emptyList())
            }
        }

        val ctx = Ctx(cancelled, onProgress, totalBytes, totalFiles)
        var sticky: ConflictResolution? = null
        // Bu işlemin az önce oluşturduğu hedefler: aynı adlı ikinci kaynak onları asla ezmemeli.
        val createdHere = HashSet<String>()
        for (src in valid) {
            if (cancelled()) return OpResult(done, skipped, failures, true, ctx.touched)
            var target = File(destDir, src.name)
            if (target.exists()) {
                val chosen = if (sameDir(src.parentFile, destDir) || target.canonicalPath in createdHere) {
                    ConflictResolution.KEEP_BOTH
                } else {
                    sticky ?: onConflict(target).also { if (it.applyToAll) sticky = it.resolution }.resolution
                }
                // Dosyayı klasörle (ya da tersini) değiştirmek veri kaybettirir: ikisini de tut.
                val effective =
                    if (chosen == ConflictResolution.REPLACE && target.isDirectory != src.isDirectory) ConflictResolution.KEEP_BOTH else chosen
                when (effective) {
                    ConflictResolution.SKIP -> {
                        skipped++
                        val (b, f) = measure(listOf(src))
                        ctx.bytesDone += b
                        ctx.filesDone += f
                        continue
                    }
                    ConflictResolution.KEEP_BOTH ->
                        target = File(destDir, uniqueName(src.name, src.isDirectory) { File(destDir, it).exists() })
                    ConflictResolution.REPLACE -> Unit
                }
            }
            try {
                if (isMove) moveItem(src, target, ctx, top = true) else copyItem(src, target, ctx)
                createdHere += target.canonicalPath
                done++
            } catch (e: OperationCancelledException) {
                return OpResult(done, skipped, failures, true, ctx.touched)
            } catch (e: IOException) {
                failures += OpFailure(src.path, e.message ?: str(R.string.err_unknown))
            } catch (e: SecurityException) {
                failures += OpFailure(src.path, str(R.string.err_no_access))
            }
        }
        return OpResult(done, skipped, failures, false, ctx.touched)
    }

    private fun copyItem(src: File, target: File, ctx: Ctx) {
        ctx.checkCancel()
        if (src.isDirectory) {
            if (!target.isDirectory && !target.mkdirs()) throw IOException(str(R.string.err_mkdir, target.name))
            ctx.touched += target
            val children = src.listFiles() ?: throw IOException(str(R.string.err_read_dir, src.name))
            for (c in children) copyItem(c, File(target, c.name), ctx)
            target.setLastModified(src.lastModified())
        } else {
            copyFile(src, target, ctx)
        }
    }

    /** Önce gizli geçici dosyaya yazar, bitince hedef ada taşır; hata/iptalde geçici dosyayı siler. */
    private fun copyFile(src: File, target: File, ctx: Ctx, sync: Boolean = false) {
        ctx.checkCancel()
        val dir = target.parentFile ?: throw IOException(str(R.string.err_bad_target_path, target.path))
        val part = File(dir, ".${target.name.hashCode().toLong() and 0xffffffffL}.dosyam-part")
        try {
            copier.copy(src, part, { b -> ctx.emit(src.name, b) }, ctx.cancelled, sync)
            if (part.length() != src.length()) throw IOException(str(R.string.err_copy_incomplete, src.name))
            part.setLastModified(src.lastModified())
            if (!part.renameTo(target)) {
                // Windows'ta renameTo var olan dosyanın üzerine yazmaz; Android'de bu dala girilmez.
                if (!(target.exists() && target.delete() && part.renameTo(target))) {
                    throw IOException(str(R.string.err_write_target, target.name))
                }
            }
        } catch (e: Throwable) {
            part.delete()
            throw e
        }
        ctx.bytesDone += src.length()
        ctx.filesDone++
        ctx.touched += target
        ctx.emit(src.name)
    }

    private fun moveItem(src: File, target: File, ctx: Ctx, top: Boolean) {
        ctx.checkCancel()
        if ((!target.exists() || src.isFile) && rename(src, target)) {
            val (b, f) = measure(listOf(target))
            ctx.bytesDone += b
            ctx.filesDone += f
            target.walkTopDown().forEach {
                ctx.touched += it
                ctx.touched += File(src, it.relativeTo(target).path)
            }
            ctx.emit(target.name)
            return
        }
        // Farklı birim (ya da yeniden adlandırılamadı): kopyala → doğrula → kaynağı sil.
        if (top) {
            val (need, _) = measure(listOf(src))
            val free = freeSpace(target.parentFile ?: target)
            if (need > free) throw IOException(noSpace(need, free))
        }
        if (src.isDirectory) {
            if (!target.isDirectory && !target.mkdirs()) throw IOException(str(R.string.err_mkdir, target.name))
            ctx.touched += target
            val children = src.listFiles() ?: throw IOException(str(R.string.err_read_dir, src.name))
            for (c in children) moveItem(c, File(target, c.name), ctx, top = false)
            target.setLastModified(src.lastModified())
            if (!src.delete()) throw IOException(str(R.string.err_delete_src_dir, src.name))
            ctx.touched += src
        } else {
            // Kaynak hemen silineceği için hedef diske yazdırılır (kart çıkarılsa/telefon kapansa da kayıp olmasın).
            copyFile(src, target, ctx, sync = true)
            if (!src.delete()) throw IOException(str(R.string.err_delete_src, src.name))
            ctx.touched += src
        }
    }

    private fun measure(files: List<File>): Pair<Long, Int> {
        var bytes = 0L
        var count = 0
        for (f in files) {
            f.walkTopDown().filter { it.isFile }.forEach {
                bytes += it.length()
                count++
            }
        }
        return bytes to count
    }

    private fun sameDir(a: File?, b: File): Boolean = a != null && a.canonicalPath == b.canonicalPath

    private fun isSelfOrAncestor(dir: File, dest: File): Boolean {
        val d = dir.canonicalPath
        val t = dest.canonicalPath
        return t == d || t.startsWith(d + File.separator)
    }

    private fun noSpace(need: Long, free: Long) =
        str(R.string.err_no_space, formatSize(need), formatSize(free))
}
