package com.dosyam.app.core.storage

import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.ops.Trash
import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

/** Klasörün doğrudan içeriği; okunamazsa null. Sıralama yapmaz. */
fun listDirectory(dir: File, showHidden: Boolean): List<FileItem>? {
    val children = dir.listFiles() ?: return null
    return children.asSequence()
        // Çöp klasörü, gizli dosyalar gösterilirken bile listelenmez (içine elle dokunmak çöpü bozar).
        .filter { it.name != Trash.DIR_NAME && (showHidden || !it.name.startsWith(".")) }
        .mapNotNull { f ->
            // Tek stat çağrısı: isDirectory/length/lastModified ayrı ayrı çağrılınca üç kez stat yapılır.
            val attrs = runCatching { Files.readAttributes(f.toPath(), BasicFileAttributes::class.java) }.getOrNull()
                ?: return@mapNotNull null
            val isDir = attrs.isDirectory
            FileItem(
                file = f,
                name = f.name,
                isDirectory = isDir,
                size = if (isDir) 0 else attrs.size(),
                lastModified = attrs.lastModifiedTime().toMillis(),
                childCount = if (isDir) f.list()?.size else null,
            )
        }
        .toList()
}

/**
 * [roots] altındaki bütün dosyalar (klasörler hariç). Gizli klasörler, çöp ve okunamayan Android/data, Android/obb atlanır.
 * MediaStore'a hiç kaydedilmemiş dosyaları (ör. başka bir uygulamanın doğrudan yazdığı bir .conf) da bulmak için.
 */
fun walkAllFiles(roots: List<File>, isCancelled: () -> Boolean = { false }): List<FileItem> {
    val out = ArrayList<FileItem>()
    for (root in roots) {
        if (!root.isDirectory) continue
        Files.walkFileTree(root.toPath(), object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (isCancelled()) return FileVisitResult.TERMINATE
                val f = dir.toFile()
                if (f == root) return FileVisitResult.CONTINUE
                val skip = f.name.startsWith(".") || f.name == Trash.DIR_NAME ||
                    (f.parentFile?.name == "Android" && f.name in setOf("data", "obb"))
                return if (skip) FileVisitResult.SKIP_SUBTREE else FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                val f = file.toFile()
                if (attrs.isRegularFile && !f.name.startsWith(".")) {
                    out += FileItem(f, f.name, false, attrs.size(), attrs.lastModifiedTime().toMillis())
                }
                return FileVisitResult.CONTINUE
            }

            override fun visitFileFailed(file: Path, exc: IOException) = FileVisitResult.CONTINUE
        })
    }
    return out
}
