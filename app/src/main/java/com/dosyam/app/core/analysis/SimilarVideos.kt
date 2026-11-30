package com.dosyam.app.core.analysis

import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaMetadataRetriever

/**
 * Yeniden sıkıştırılmış (ör. WhatsApp) aynı videolar. Süreleri en çok [MAX_DURATION_DIFF_MS] ve en-boy oranları
 * yakın olanlar aday olur (çoğu video böylece hiç kare çözülmeden elenir); adayların [FRAME_POINTS] noktalarındaki
 * kareleri [SimilarImages] ölçütüyle (fotoğraftan gevşek eşiklerle) karşılaştırılır, hepsi tutarsa aynı video sayılır.
 *
 * Eşikler 279 videoluk ölçümden: kopyaların süreleri çoğunlukla ms'sine kadar aynı (en çok 33 ms fark); kareleri
 * yeniden sıkıştırma ve kare kayması yüzünden fotoğraftan çok farklı (dHash 6'ya, blok farkı 11.8'e kadar).
 */
object SimilarVideos {
    const val MAX_DURATION_DIFF_MS = 50L
    const val MAX_HASH_DISTANCE = 6
    const val MAX_BLOCK_DIFF = 12.0
    val FRAME_POINTS = listOf(0.25, 0.5, 0.75)

    /** [width] x [height]: göründüğü yönde. */
    data class Meta(val width: Int, val height: Int, val durationMs: Long)

    fun compatible(a: Meta, b: Meta): Boolean = kotlin.math.abs(a.durationMs - b.durationMs) <= MAX_DURATION_DIFF_MS

    fun same(a: List<SimilarImages.Signature>, b: List<SimilarImages.Signature>): Boolean =
        a.size == b.size && a.zip(b).all { (x, y) -> SimilarImages.same(x, y, MAX_HASH_DISTANCE, MAX_BLOCK_DIFF) }

    /** Süre ve göründüğü yöndeki en-boy; okunamazsa null. */
    fun meta(path: String): Meta? = retrieve(path) { r ->
        val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return@retrieve null
        val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return@retrieve null
        val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: return@retrieve null
        val rotation = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        if (w <= 0 || h <= 0 || d <= 0) null
        else if (rotation % 180 == 90) Meta(h, w, d) else Meta(w, h, d)
    }

    /** [points] noktalarındaki karelerin özetleri; bir kare bile alınamazsa null. */
    fun signatures(path: String, meta: Meta, points: List<Double> = FRAME_POINTS): List<SimilarImages.Signature>? = retrieve(path) { r ->
        points.map { point ->
            val us = (meta.durationMs * point * 1000).toLong()
            val frame = r.getScaledFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST, 256, 256) ?: return@retrieve null
            val upright = upright(frame, meta)
            SimilarImages.signatureOf(upright).also { upright.recycle(); if (frame !== upright) frame.recycle() } ?: return@retrieve null
        }
    }

    /** Kare, videonun göründüğü yönde değilse (döndürme bilgisi uygulanmamışsa) çevrilir. */
    private fun upright(frame: Bitmap, meta: Meta): Bitmap {
        if ((frame.width > frame.height) == (meta.width > meta.height) || frame.width == frame.height) return frame
        return Bitmap.createBitmap(frame, 0, 0, frame.width, frame.height, Matrix().apply { postRotate(90f) }, true)
    }

    private inline fun <T> retrieve(path: String, block: (MediaMetadataRetriever) -> T?): T? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(path)
            block(r)
        } catch (e: Exception) {
            null
        } finally {
            runCatching { r.release() }
        }
    }
}
