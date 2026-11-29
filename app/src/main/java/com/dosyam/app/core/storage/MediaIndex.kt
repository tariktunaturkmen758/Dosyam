package com.dosyam.app.core.storage

import android.content.Context
import android.provider.MediaStore
import com.dosyam.app.core.model.Category
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.ops.Trash
import com.dosyam.app.core.util.matchesQuery
import com.dosyam.app.core.util.naturalCompare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Gizli yollar (herhangi bir parçası "." ile başlayan) gizlenir; çöp klasörü her zaman gizlenir. */
internal fun filterVisible(items: List<FileItem>, showHidden: Boolean): List<FileItem> = items.filter { item ->
    val segments = item.file.invariantSeparatorsPath.split('/')
    when {
        Trash.DIR_NAME in segments -> false
        showHidden -> true
        else -> segments.none { it.startsWith(".") }
    }
}

/**
 * MediaStore'daki tüm dosyaların bellekte tutulan anlık görüntüsü. Kategoriler, son dosyalar ve
 * arama bunun üzerinden süzülür; dosya işlemlerinden sonra [invalidate] ile tazelenir.
 */
class MediaIndex(private val context: Context) {
    private val mutex = Mutex()
    @Volatile private var cache: List<FileItem>? = null

    fun invalidate() {
        cache = null
    }

    suspend fun snapshot(): List<FileItem> = mutex.withLock {
        cache ?: withContext(Dispatchers.IO) { filterVisible(query(), showHidden = false) }.also { cache = it }
    }

    suspend fun counts(): Map<Category, Int> {
        val byKind = snapshot().groupingBy { it.kind }.eachCount()
        return Category.entries.associateWith { byKind[it.kind] ?: 0 }
    }

    /** Kategori başına toplam bayt (ana sayfadaki disk haritası için). */
    suspend fun sizes(): Map<Category, Long> {
        val byKind = snapshot().groupBy { it.kind }.mapValues { (_, list) -> list.sumOf { it.size } }
        return Category.entries.associateWith { byKind[it.kind] ?: 0L }
    }

    suspend fun list(category: Category): List<FileItem> =
        snapshot().filter { it.kind == category.kind }.sortedByDescending { it.lastModified }

    suspend fun recent(days: Int = 30, limit: Int = 100): List<FileItem> {
        val since = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
        return snapshot().asSequence()
            .filter { !it.isDirectory && it.lastModified >= since }
            .sortedByDescending { it.lastModified }
            .take(limit)
            .toList()
    }

    suspend fun search(query: String, category: Category?, limit: Int = 500): List<FileItem> {
        if (query.isBlank() && category == null) return emptyList()
        return snapshot().asSequence()
            .filter { category == null || it.kind == category.kind }
            .filter { matchesQuery(it.name, query) }
            .take(limit)
            .sortedWith(compareBy<FileItem> { !it.isDirectory }.thenComparator { a, b -> naturalCompare(a.name, b.name) })
            .toList()
    }

    private fun query(): List<FileItem> {
        val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            COLUMN_FORMAT,
        )
        val out = ArrayList<FileItem>()
        context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
            val iPath = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
            val iSize = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
            val iDate = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
            val iFormat = c.getColumnIndexOrThrow(COLUMN_FORMAT)
            while (c.moveToNext()) {
                val path = c.getString(iPath) ?: continue
                val file = File(path)
                val isDir = c.getInt(iFormat) == FORMAT_ASSOCIATION
                out += FileItem(
                    file = file,
                    name = file.name,
                    isDirectory = isDir,
                    size = if (isDir) 0 else c.getLong(iSize),
                    lastModified = c.getLong(iDate) * 1000,
                )
            }
        }
        return out
    }

    private companion object {
        const val COLUMN_FORMAT = "format" // gizli API değil ama sabiti yayımlanmamış
        const val FORMAT_ASSOCIATION = 0x3001 // MTP: klasör
    }
}

/** Ana sayfa "Kategoriler" sırası. */
val CategoryOrder = listOf(
    Category.VIDEOS, Category.IMAGES, Category.AUDIO, Category.DOCUMENTS, Category.PDF, Category.ARCHIVES, Category.APK,
)
