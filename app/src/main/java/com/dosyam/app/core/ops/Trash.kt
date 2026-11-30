package com.dosyam.app.core.ops

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import com.dosyam.app.core.util.uniqueName
import java.io.File
import java.io.IOException
import java.util.Properties

data class TrashEntry(
    val trashedFile: File,
    val infoFile: File,
    val originalPath: String,
    val deletedAt: Long,
    val isDirectory: Boolean,
    val size: Long,
) {
    val name: String get() = File(originalPath).name
}

/**
 * Silinen öğeyi kendi biriminin kökündeki gizli çöp klasörüne taşır (aynı birim → anında).
 * Bilgiler öğenin yanındaki `.info` dosyasında durur; uygulama yeniden kurulsa da kaybolmaz.
 */
class Trash(private val volumeRootOf: (File) -> File) {

    fun moveToTrash(file: File, now: Long = System.currentTimeMillis()): TrashEntry {
        if (!file.exists()) throw IOException(str(R.string.err_file_missing, file.name))
        val dir = trashDirFor(file)
        var k = 0
        while (File(dir, "$now-$k").exists() || File(dir, "$now-$k.info").exists()) k++
        val trashed = File(dir, "$now-$k")
        val info = File(dir, "$now-$k.info")
        val isDir = file.isDirectory
        val size = if (isDir) file.walkTopDown().filter { it.isFile }.sumOf { it.length() } else file.length()
        writeInfo(info, file.path, now, isDir, size)
        if (!file.renameTo(trashed)) {
            info.delete()
            throw IOException(str(R.string.err_to_trash, file.name))
        }
        return TrashEntry(trashed, info, file.path, now, isDir, size)
    }

    fun list(volumeRoots: List<File>): List<TrashEntry> =
        volumeRoots.flatMap { root ->
            val dir = File(root, DIR_NAME)
            dir.listFiles { f -> f.name.endsWith(".info") }.orEmpty().mapNotNull { readEntry(dir, it) }
        }.sortedByDescending { it.deletedAt }

    fun restore(entry: TrashEntry): File {
        val original = File(entry.originalPath)
        val parent = original.parentFile ?: throw IOException(str(R.string.err_bad_location, entry.originalPath))
        if (!parent.isDirectory && !parent.mkdirs()) throw IOException(str(R.string.err_mkdir, parent.path))
        val target = File(parent, uniqueName(original.name, entry.isDirectory) { File(parent, it).exists() })
        if (!entry.trashedFile.renameTo(target)) throw IOException(str(R.string.err_restore, original.name))
        entry.infoFile.delete()
        return target
    }

    fun deletePermanently(entry: TrashEntry) {
        if (entry.trashedFile.exists() && !entry.trashedFile.deleteRecursively()) {
            throw IOException(str(R.string.err_delete, entry.name))
        }
        entry.infoFile.delete()
    }

    fun purgeOlderThan(volumeRoots: List<File>, now: Long, maxAgeMs: Long = 30L * 24 * 60 * 60 * 1000): Int {
        var removed = 0
        for (e in list(volumeRoots)) {
            if (now - e.deletedAt > maxAgeMs) {
                runCatching { deletePermanently(e) }.onSuccess { removed++ }
            }
        }
        return removed
    }

    private fun trashDirFor(file: File): File {
        val dir = File(volumeRootOf(file), DIR_NAME)
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException(str(R.string.err_trash_dir))
        File(dir, ".nomedia").let { if (!it.exists()) it.createNewFile() }
        return dir
    }

    private fun writeInfo(info: File, originalPath: String, deletedAt: Long, isDir: Boolean, size: Long) {
        val p = Properties()
        p["originalPath"] = originalPath
        p["deletedAt"] = deletedAt.toString()
        p["isDirectory"] = isDir.toString()
        p["size"] = size.toString()
        info.writer(Charsets.UTF_8).use { p.store(it, null) }
    }

    private fun readEntry(dir: File, info: File): TrashEntry? = runCatching {
        val p = Properties().apply { info.reader(Charsets.UTF_8).use { load(it) } }
        val trashed = File(dir, info.name.removeSuffix(".info"))
        if (!trashed.exists()) return null
        TrashEntry(
            trashedFile = trashed,
            infoFile = info,
            originalPath = p.getProperty("originalPath") ?: return null,
            deletedAt = p.getProperty("deletedAt")?.toLong() ?: return null,
            isDirectory = p.getProperty("isDirectory").toBoolean(),
            size = p.getProperty("size")?.toLongOrNull() ?: 0,
        )
    }.getOrNull()

    companion object {
        const val DIR_NAME = ".Dosyam_Cop"
    }
}
