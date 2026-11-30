package com.dosyam.app.core.storage

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import java.io.File

data class VolumeInfo(
    val label: String,
    val root: File,
    val totalBytes: Long,
    val freeBytes: Long,
    val isPrimary: Boolean,
    val isRemovable: Boolean,
)

/** Takılı depolama birimleri: dahili hafıza, SD kart, USB. */
fun storageVolumes(context: Context): List<VolumeInfo> {
    val sm = context.getSystemService(StorageManager::class.java)
    return sm.storageVolumes
        .filter { it.state == Environment.MEDIA_MOUNTED || it.state == Environment.MEDIA_MOUNTED_READ_ONLY }
        .mapNotNull { v ->
            val dir = v.directory ?: return@mapNotNull null
            val stat = runCatching { StatFs(dir.path) }.getOrNull() ?: return@mapNotNull null
            VolumeInfo(
                label = if (v.isPrimary) str(R.string.internal_storage) else v.getDescription(context),
                root = dir,
                totalBytes = stat.totalBytes,
                freeBytes = stat.availableBytes,
                isPrimary = v.isPrimary,
                isRemovable = v.isRemovable,
            )
        }
        .sortedByDescending { it.isPrimary }
}

fun volumeRootOf(context: Context, file: File): File =
    context.getSystemService(StorageManager::class.java).getStorageVolume(file)?.directory
        ?: Environment.getExternalStorageDirectory()

/**
 * Okunur yol: "/storage/emulated/0/DCIM/Kamera" → "Dahili depolama › DCIM › Kamera".
 * [roots]: (kök yolu, birim adı). Hiçbir köke girmeyen yol olduğu gibi döner.
 */
fun friendlyPath(path: String, roots: List<Pair<String, String>>): String {
    val p = path.trimEnd('/')
    val (root, label) = roots.filter { (r, _) -> p == r || p.startsWith("$r/") }.maxByOrNull { it.first.length } ?: return path
    val rest = p.removePrefix(root).split('/').filter { it.isNotEmpty() }
    return (listOf(label) + rest).joinToString(" › ")
}
