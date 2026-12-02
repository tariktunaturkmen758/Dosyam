package com.dosyam.app.player

import com.dosyam.app.core.model.FileKind
import com.dosyam.app.core.model.fileKindOf
import com.dosyam.app.core.util.normalizeForSearch
import java.io.File
import kotlin.math.min

data class Playlist(val items: List<File>, val index: Int) {
    val hasNext: Boolean get() = index < items.lastIndex
    val hasPrevious: Boolean get() = index > 0
}

/** [candidates] sırasını koruyarak yalnız [kind] türündeki dosyalardan liste kurar; tıklanan yoksa başa eklenir. */
fun buildPlaylist(clicked: File, candidates: List<File>, kind: FileKind): Playlist {
    val items = candidates.filter { fileKindOf(it.name, false) == kind }
    val i = items.indexOf(clicked)
    return if (i >= 0) Playlist(items, i) else Playlist(listOf(clicked) + items, 0)
}

private val SUBTITLE_EXTS = setOf("srt", "vtt", "ass", "ssa")

/** "film.srt", "film.tr.srt" gibi aynı taban adlı altyazılar (büyük/küçük harf ve I/ı duyarsız). */
fun findSubtitles(video: File, folderFiles: List<File>): List<File> {
    val base = normalizeForSearch(video.nameWithoutExtension)
    return folderFiles.filter { f ->
        if (f.extension.lowercase() !in SUBTITLE_EXTS) return@filter false
        val stem = normalizeForSearch(f.nameWithoutExtension)
        // "film" ya da "film.<dil>" (dil eki noktasız, kısa)
        stem == base || (stem.startsWith("$base.") && !stem.removePrefix("$base.").contains('.'))
    }
}

fun subtitleMime(file: File): String = when (file.extension.lowercase()) {
    "vtt" -> "text/vtt"
    "ass", "ssa" -> "text/x-ssa"
    else -> "application/x-subrip"
}

/** Kaldığı yerden devam önerilsin mi: 5 sn'den ileri ve sürenin %95'inden geri. */
fun shouldOfferResume(positionMs: Long, durationMs: Long): Boolean =
    durationMs > 0 && positionMs > 5_000 && positionMs < durationMs * 95 / 100

/** Yatay sürükleme → sarma miktarı. Ekranın tam genişliği min(süre, 2 dk)'ya karşılık gelir. */
fun dragToSeekMs(dxPx: Float, widthPx: Float, durationMs: Long): Long =
    (dxPx / widthPx * min(durationMs, 120_000L)).toLong()

/** Dikey sürükleme → yeni düzey (parlaklık/ses). Yukarı artırır; tam yükseklik 1.0; 0..1 arası. */
fun dragToLevel(current: Float, dyPx: Float, heightPx: Float): Float =
    (current - dyPx / heightPx).coerceIn(0f, 1f)

enum class TapZone { LEFT, CENTER, RIGHT }

fun tapZone(x: Float, widthPx: Float): TapZone = when {
    x < widthPx / 3 -> TapZone.LEFT
    x > widthPx * 2 / 3 -> TapZone.RIGHT
    else -> TapZone.CENTER
}

val SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

/** "0:07", "12:34", "1:02:03". */
fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0) / 1000)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/**
 * Altyazı baytlarını metne çevirir: geçerli UTF-8 ise (BOM atılarak) olduğu gibi; değilse Türkçe altyazı
 * sitelerinin yaygın kodlaması Windows-1254 kabul edilir.
 */
fun decodeSubtitleText(bytes: ByteArray): String {
    val hasBom = bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
    val body = if (hasBom) bytes.copyOfRange(3, bytes.size) else bytes
    return try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(body)).toString()
    } catch (e: java.nio.charset.CharacterCodingException) {
        String(body, charset("windows-1254"))
    }
}

/**
 * Tıklanan videonun klasöründen (tek listeleme) ad sırasına göre oynatma listesi ve her videonun altyazıları.
 * Tıklanan dosya listede yoksa başa eklenir.
 */
fun folderPlaylist(clicked: File, folderFiles: List<File>): Pair<List<Pair<File, List<File>>>, Int> {
    val videos = folderFiles.filter { fileKindOf(it.name, false) == FileKind.VIDEO }
        .sortedWith { a, b -> com.dosyam.app.core.util.naturalCompare(a.name, b.name) }
        .let { if (clicked in it) it else listOf(clicked) + it }
    return videos.map { it to findSubtitles(it, folderFiles) } to videos.indexOf(clicked)
}

/**
 * Ekranda görülen sırayla (sıralama ve kategori ne ise) oynatma listesi: yalnız videolar, farklı klasörlerden olabilir.
 * Altyazılar için her klasör [listFolder] ile yalnız bir kez listelenir.
 */
fun listPlaylist(clicked: File, ordered: List<File>, listFolder: (File) -> List<File>): Pair<List<Pair<File, List<File>>>, Int> {
    val videos = ordered.filter { fileKindOf(it.name, false) == FileKind.VIDEO }
        .let { if (clicked in it) it else listOf(clicked) + it }
    val cache = HashMap<File, List<File>>()
    val items = videos.map { v ->
        val folder = v.parentFile?.let { dir -> cache.getOrPut(dir) { listFolder(dir) } }.orEmpty()
        v to findSubtitles(v, folder)
    }
    return items to videos.indexOf(clicked)
}

/** Videoya iki parmakla yakınlaştırma: ölçek ve ekran ortasına göre kayma (piksel). */
data class VideoZoom(val scale: Float = 1f, val tx: Float = 0f, val ty: Float = 0f)

const val MAX_VIDEO_ZOOM = 5f

/**
 * Parmakların ortası ([cx], [cy], ekran ortasına göre) sabit kalacak şekilde [factor] kadar büyütür, [panX]/[panY]
 * kadar kaydırır. Ölçek 1..[MAX_VIDEO_ZOOM]; görüntünün kenarı ekranın içine kaçmaz.
 */
fun VideoZoom.step(factor: Float, panX: Float, panY: Float, cx: Float, cy: Float, width: Float, height: Float): VideoZoom {
    val s = (scale * factor).coerceIn(1f, MAX_VIDEO_ZOOM)
    val f = s / scale
    val mx = (s - 1) * width / 2
    val my = (s - 1) * height / 2
    return VideoZoom(
        s,
        (cx - (cx - tx) * f + panX).coerceIn(-mx, mx),
        (cy - (cy - ty) * f + panY).coerceIn(-my, my),
    )
}
