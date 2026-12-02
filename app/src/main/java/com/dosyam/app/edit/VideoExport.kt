package com.dosyam.app.edit

import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.effect.Crop
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.SingleColorLut
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import java.io.File

/** Ekranda görünen boyut (videonun kendi döndürme bilgisi uygulanmış) ve süre. */
data class VideoMeta(val width: Int, val height: Int, val durationMs: Long)

fun readVideoMeta(file: File): VideoMeta? = runCatching {
    MediaMetadataRetriever().use { r ->
        r.setDataSource(file.path)
        val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)!!.toInt()
        val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)!!.toInt()
        val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val (dw, dh) = displaySize(w, h, rot)
        VideoMeta(dw, dh, r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong())
    }
}.getOrNull()

/**
 * Düzenlemeyi Transformer bileşimine çevirir. Klipler sırayla; birden çoksa hepsi ilk klibin boyutuna (oran
 * korunarak, kenarlar siyah) getirilir. Etkiler her klibe aynı sırayla uygulanır: hız → boyut → döndürme → kırpma.
 * Müzik, video bitene kadar döngüyle çalan ayrı bir ses sırasıdır; videonun sesiyle karışır (ses kapalıysa tek başına).
 * [instagram] ise renk sonrası 1080p'ye küçültülür ve en fazla 30 kare/sn olur; renk ya da Instagram varsa HDR, SDR'ye çevrilir.
 */
fun buildComposition(edit: VideoEdit, metas: Map<String, VideoMeta>, instagram: Boolean = false): Composition {
    val first = metas.getValue(edit.clips.first().path)
    val (outW, outH) = evenSize(first.width, first.height)
    val merge = edit.clips.size > 1

    fun videoEffects(): List<Effect> = buildList {
        // Hız: görüntü zaman damgaları SpeedChangeEffect ile, ses Sonic ile (perde korunur).
        // (EditedMediaItem.setSpeed Media3 1.9.4'te dışa aktarmayı takıyordu.)
        if (edit.speed != 1f) add(SpeedChangeEffect(edit.speed))
        if (merge) add(Presentation.createForWidthAndHeight(outW, outH, Presentation.LAYOUT_SCALE_TO_FIT))
        // Media3 saat yönünün tersine döndürür; önizlemedeki "döndür" saat yönünde.
        if (edit.rotation != 0) add(ScaleAndRotateTransformation.Builder().setRotationDegrees((360 - edit.rotation).toFloat()).build())
        if (edit.crop != CropRect()) ndcOf(edit.crop).let { add(Crop(it[0], it[1], it[2], it[3])) }
        if (edit.colored) add(SingleColorLut.createFromCube(colorLutCube(colorMatrixOf(edit.adjust, edit.filter))))
        if (instagram) {
            val (dw, dh) = displaySize(outW, outH, edit.rotation)
            val (w, h) = instagramVideoSize(Math.round(dw * edit.crop.width), Math.round(dh * edit.crop.height))
            add(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT))
            add(FrameDropEffect.createDefaultFrameDropEffect(INSTAGRAM_FPS))
        }
    }

    val items = edit.clips.map { clip ->
        val media = MediaItem.Builder().setUri(Uri.fromFile(File(clip.path))).apply {
            // Kesilmediyse aralık verme (gereksiz yere yeniden kodlamaya zorlamasın).
            if (clip.trimmed) setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder().setStartPositionMs(clip.startMs).setEndPositionMs(clip.endMs).build(),
            )
        }.build()
        EditedMediaItem.Builder(media)
            .setRemoveAudio(edit.muted)
            .setEffects(Effects(if (edit.speed != 1f) listOf(SonicAudioProcessor().apply { setSpeed(edit.speed) }) else emptyList(), videoEffects()))
            .build()
    }
    val sequences = mutableListOf(
        if (edit.muted) EditedMediaItemSequence.withVideoFrom(items) else EditedMediaItemSequence.withAudioAndVideoFrom(items),
    )
    edit.musicPath?.let { path ->
        val music = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(File(path)))).setRemoveVideo(true).build()
        sequences += EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO)).addItem(music).setIsLooping(true).build()
    }
    return Composition.Builder(sequences).apply {
        // Renk tablosu HDR'de çalışmaz; Instagram da HDR'yi soluk gösterir.
        if (instagram || edit.colored) setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
    }.build()
}
