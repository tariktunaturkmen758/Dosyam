package com.dosyam.app.ui.files

import android.content.Context
import android.media.MediaMetadataRetriever
import android.provider.MediaStore
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.model.FileKind
import com.dosyam.app.player.formatTime
import com.dosyam.app.ui.theme.MetaText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Video süreleri (ms): önce MediaStore kaydı (hızlı), yoksa dosyanın kendisinden; bellekte önbellekli. */
object VideoDurations {
    private val cache = LruCache<String, Long>(1000)

    private fun key(file: File) = "${file.path}:${file.lastModified()}"

    fun cached(file: File): Long? = cache[key(file)]

    /** Okunamazsa (bozuk ya da video değil) null. Ağır olabilir: ana iş parçacığında çağırma. */
    fun load(context: Context, file: File): Long? {
        cached(file)?.let { return it }
        val ms = fromMediaStore(context, file) ?: fromFile(file) ?: return null
        cache.put(key(file), ms)
        return ms
    }

    private fun fromMediaStore(context: Context, file: File): Long? = runCatching {
        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Video.Media.DURATION),
            "${MediaStore.Video.Media.DATA} = ?",
            arrayOf(file.path),
            null,
        )?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null }
    }.getOrNull()?.takeIf { it > 0 }

    private fun fromFile(file: File): Long? = runCatching {
        MediaMetadataRetriever().use { r ->
            r.setDataSource(file.path)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        }
    }.getOrNull()?.takeIf { it > 0 }
}

/** Videonun süresi; yüklenene kadar ve video değilse null. */
@Composable
fun rememberVideoDuration(item: FileItem): Long? {
    val context = LocalContext.current
    val isVideo = item.kind == FileKind.VIDEO
    return produceState(if (isVideo) VideoDurations.cached(item.file) else null, item.file.path, item.lastModified) {
        if (isVideo && value == null) value = withContext(Dispatchers.IO) { VideoDurations.load(context, item.file) }
    }.value
}

/** Küçük resmin köşesindeki süre etiketi ("12:04"). */
@Composable
fun DurationBadge(ms: Long, modifier: Modifier = Modifier) {
    Text(
        formatTime(ms),
        modifier.padding(4.dp).background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
        color = Color.White,
        style = MetaText.small.copy(fontSize = 11.sp, lineHeight = 14.sp),
    )
}
