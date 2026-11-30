package com.dosyam.app.core.analysis

import com.dosyam.app.core.model.FileKind
import com.dosyam.app.core.model.extensionOf
import com.dosyam.app.core.model.fileKindOf
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.FileVisitResult
import java.nio.file.FileVisitor
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.util.PriorityQueue

data class FileEntry(val file: File, val size: Long, val lastModified: Long)

data class ScanResult(
    val bytesByKind: Map<FileKind, Long>,
    val countByKind: Map<FileKind, Int>,
    val totalBytes: Long,
    val fileCount: Int,
    /** Eşiğin üstündeki en büyük dosyalar, büyükten küçüğe. */
    val largeFiles: List<FileEntry>,
    /** Tamamen boş klasör ağaçlarının en üstteki klasörleri. */
    val emptyDirs: List<File>,
    val apks: List<FileEntry>,
    /** Kopya adayları: aynı boyutta en az iki dosya. İçerik [DuplicateFinder] ile doğrulanır. */
    val sameSizeGroups: List<List<FileEntry>>,
    /** Tüm resimler: yeniden sıkıştırılmış (baytları farklı, ör. WhatsApp) kopyalar için [SimilarImages]. */
    val images: List<FileEntry> = emptyList(),
    /** Tüm videolar (gizli klasörler hariç): yeniden sıkıştırılmış kopyalar için [SimilarVideos]. */
    val videos: List<FileEntry> = emptyList(),
)

/** Kök klasörlerde silinmemesi gereken standart Android klasörleri (boş olsalar da). */
private val STANDARD_ROOT_DIRS = setOf(
    "Alarms", "Android", "Audiobooks", "DCIM", "Documents", "Download", "Movies", "Music",
    "Notifications", "Pictures", "Podcasts", "Recordings", "Ringtones",
)

/**
 * Depolamayı bir kez dolaşıp tür dağılımını, büyük dosyaları, boş klasörleri, APK'ları ve kopya adaylarını çıkarır.
 * Sembolik bağlantılar izlenmez; okunamayan klasörler (Android/data gibi) atlanır.
 */
class StorageScanner(
    private val skippedDirNames: Set<String> = setOf(".Dosyam_Cop", ".Dosyam_Kasa"),
    private val largeThreshold: Long = 25L * 1024 * 1024,
    private val largeLimit: Int = 200,
    private val duplicateMinSize: Long = 100L * 1024,
) {
    private class Frame(val dir: File) {
        var hasContent = false
        val emptyChildren = mutableListOf<File>()
    }

    fun scan(roots: List<File>, onProgress: (files: Int, dir: File) -> Unit = { _, _ -> }, isCancelled: () -> Boolean = { false }): ScanResult {
        val bytes = HashMap<FileKind, Long>()
        val counts = HashMap<FileKind, Int>()
        var total = 0L
        var fileCount = 0
        val large = PriorityQueue<FileEntry>(compareBy { it.size })
        val empty = mutableListOf<File>()
        val apks = mutableListOf<FileEntry>()
        val bySize = HashMap<Long, MutableList<FileEntry>>()
        val images = mutableListOf<FileEntry>()
        val videos = mutableListOf<FileEntry>()

        for (root in roots) {
            if (!root.isDirectory) continue
            val stack = ArrayDeque<Frame>()
            var hiddenDepth = 0
            Files.walkFileTree(root.toPath(), object : FileVisitor<Path> {
                override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (isCancelled()) return FileVisitResult.TERMINATE
                    val f = dir.toFile()
                    if (stack.isNotEmpty() && skip(f)) {
                        stack.last().hasContent = true // içeriği bilinmiyor: üst klasör boş sayılmasın
                        return FileVisitResult.SKIP_SUBTREE
                    }
                    stack.addLast(Frame(f))
                    if (stack.size > 1 && f.name.startsWith(".")) hiddenDepth++
                    return FileVisitResult.CONTINUE
                }

                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    stack.lastOrNull()?.hasContent = true
                    if (!attrs.isRegularFile) return FileVisitResult.CONTINUE
                    val f = file.toFile()
                    val size = attrs.size()
                    val entry = FileEntry(f, size, attrs.lastModifiedTime().toMillis())
                    val kind = fileKindOf(f.name, false)
                    bytes[kind] = (bytes[kind] ?: 0L) + size
                    counts[kind] = (counts[kind] ?: 0) + 1
                    total += size
                    fileCount++
                    if (size >= largeThreshold) {
                        large.add(entry)
                        if (large.size > largeLimit) large.poll()
                    }
                    if (extensionOf(f.name) == "apk") apks.add(entry)
                    // Resimlerde alt sınır yok: WhatsApp fotoğraflarının çoğu 100 KB'ın altında.
                    val isImage = kind == FileKind.IMAGE
                    if (size > 0 && (isImage || size >= duplicateMinSize)) bySize.getOrPut(size) { mutableListOf() }.add(entry)
                    // WhatsApp kopyaları galeriye kaydedilmiş, paylaşılmış ya da taşınmış olabilir: yalnız WhatsApp klasörüne bakılmaz.
                    // Gizli klasörler (.thumbnails, başka uygulamaların çöp kutuları) kullanıcının fotoğrafı değil: karşılaştırılmaz.
                    if (isImage && size > 0 && hiddenDepth == 0) images.add(entry)
                    if (kind == FileKind.VIDEO && size > 0 && hiddenDepth == 0) videos.add(entry)
                    if (fileCount % 500 == 0) onProgress(fileCount, f.parentFile ?: f)
                    return if (isCancelled()) FileVisitResult.TERMINATE else FileVisitResult.CONTINUE
                }

                override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult {
                    stack.lastOrNull()?.hasContent = true
                    return FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult {
                    val frame = stack.removeLast()
                    if (stack.isNotEmpty() && frame.dir.name.startsWith(".")) hiddenDepth--
                    val parent = stack.lastOrNull()
                    if (exc != null) frame.hasContent = true
                    when {
                        parent == null -> empty += frame.emptyChildren.filter { it.name !in STANDARD_ROOT_DIRS }
                        frame.hasContent -> {
                            empty += frame.emptyChildren
                            parent.hasContent = true
                        }
                        // Gizli boş klasörler (ör. .thumbnails) uygulamaların işaretidir: içerik sayılır, önerilmez.
                        frame.dir.name.startsWith(".") -> parent.hasContent = true
                        else -> parent.emptyChildren += frame.dir
                    }
                    return FileVisitResult.CONTINUE
                }
            })
        }

        return ScanResult(
            bytesByKind = bytes,
            countByKind = counts,
            totalBytes = total,
            fileCount = fileCount,
            largeFiles = large.sortedByDescending { it.size },
            emptyDirs = empty.sortedBy { it.path.lowercase() },
            apks = apks.sortedByDescending { it.size },
            sameSizeGroups = bySize.values.filter { it.size >= 2 },
            images = images,
            videos = videos,
        )
    }

    private fun skip(dir: File): Boolean =
        dir.name in skippedDirNames || (dir.parentFile?.name == "Android" && dir.name in setOf("data", "obb"))
}

/** [similar]: içerikler bayt bayt aynı değil, görüntü aynı (ör. WhatsApp'ın yeniden sıkıştırdığı kopya). */
data class DuplicateGroup(val files: List<FileEntry>, val similar: Boolean = false) {
    val size: Long get() = files.first().size
    /** Önerilen saklanırsa kazanılacak alan. */
    val wastedBytes: Long get() = files.sumOf { it.size } - suggestedKeep.size
    /**
     * Saklanması önerilen: aynı dosyalarda en eski (asıl olması en olası), eşitse yolu en kısa olan.
     * Benzer fotoğraflarda önce en büyüğü (en az sıkıştırılmış, en kaliteli).
     */
    val suggestedKeep: FileEntry get() {
        val oldest = compareBy<FileEntry> { it.lastModified }.thenBy { it.file.path.length }
        return files.minWith(if (similar) compareByDescending<FileEntry> { it.size }.then(oldest) else oldest)
    }
}

/**
 * Aynı boyuttaki dosyaların içeriğini karşılaştırır: önce baş ve sondan alınan örneğin özeti, eşleşenlerde
 * dosyanın tamamının SHA-256 özeti. Yalnız tamamı aynı olanlar kopya sayılır.
 */
class DuplicateFinder(private val sampleSize: Int = 64 * 1024) {
    fun find(candidates: List<List<FileEntry>>, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }, isCancelled: () -> Boolean = { false }): List<DuplicateGroup> {
        val result = mutableListOf<DuplicateGroup>()
        candidates.forEachIndexed { i, group ->
            if (isCancelled()) return result
            group.groupBy { runCatching { sampleHash(it.file) }.getOrNull() }
                .filter { (key, list) -> key != null && list.size >= 2 }
                .values
                .forEach { sampled ->
                    sampled.groupBy { runCatching { fullHash(it.file) }.getOrNull() }
                        .filter { (key, list) -> key != null && list.size >= 2 }
                        .values
                        .forEach { result += DuplicateGroup(it) }
                }
            onProgress(i + 1, candidates.size)
        }
        return result.sortedByDescending { it.wastedBytes }
    }

    private fun sampleHash(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        RandomAccessFile(file, "r").use { raf ->
            val len = raf.length()
            val buf = ByteArray(minOf(sampleSize.toLong(), len).toInt())
            raf.readFully(buf); md.update(buf)
            if (len > sampleSize) {
                raf.seek(len - buf.size); raf.readFully(buf); md.update(buf)
            }
        }
        return md.digest().toHex()
    }

    private fun fullHash(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().toHex()
    }

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
}
