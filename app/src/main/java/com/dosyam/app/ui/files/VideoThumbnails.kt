package com.dosyam.app.ui.files

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import java.io.File

/**
 * Sistemin (MediaStore) hazır video küçük resmi. Galeri de bunu kullanır; sistem önbelleğinde durduğu için
 * videonun içinden kare çıkarmaktan çok daha hızlıdır ve uygulama kapanıp açılınca kaybolmaz.
 * Video MediaStore'da değilse null.
 */
fun systemVideoThumbnail(context: Context, file: File, size: Size): Bitmap? = runCatching {
    val id = context.contentResolver.query(
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        arrayOf(MediaStore.Video.Media._ID),
        "${MediaStore.Video.Media.DATA} = ?",
        arrayOf(file.path),
        null,
    )?.use { c -> if (c.moveToFirst()) c.getLong(0) else null } ?: return null
    context.contentResolver.loadThumbnail(ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id), size, null)
}.getOrNull()

/** Coil modeli: video dosyasının küçük resmi. */
data class VideoThumb(val file: File)

/** Önce sistem küçük resmi; yoksa (MediaStore'da değil) Coil'in kare çıkaran yoluna düşer. */
class VideoThumbFetcher(private val data: VideoThumb, private val options: Options, private val loader: ImageLoader) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        val bitmap = systemVideoThumbnail(options.context, data.file, Size(320, 320))
        if (bitmap != null) return ImageFetchResult(bitmap.asImage(), isSampled = true, dataSource = DataSource.DISK)
        // Yedek: dosyanın kendisini Coil'e ver (VideoFrameDecoder kare çıkarır).
        // Coil 3'te File doğrudan getirilmez; önce Uri'ye eşlenmesi gerekir.
        val mapped = loader.components.map(data.file, options)
        val fallback = loader.components.newFetcher(mapped, options, loader)?.first ?: return null
        // Uzantısız dosyada (ör. çöpteki) tür bilinmez ve kare çıkaran çözücü seçilmez: video olduğu zaten belli.
        val r = fallback.fetch()
        return if (r is SourceFetchResult && r.mimeType == null) SourceFetchResult(r.source, "video/mp4", r.dataSource) else r
    }

    class Factory : Fetcher.Factory<VideoThumb> {
        override fun create(data: VideoThumb, options: Options, imageLoader: ImageLoader): Fetcher =
            VideoThumbFetcher(data, options, imageLoader)
    }
}

/** Bellek önbelleği anahtarı: dosya değişirse yeni küçük resim. */
class VideoThumbKeyer : Keyer<VideoThumb> {
    override fun key(data: VideoThumb, options: Options): String = "vthumb:${data.file.path}:${data.file.lastModified()}"
}
