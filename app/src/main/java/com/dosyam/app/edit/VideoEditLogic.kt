package com.dosyam.app.edit

/** Videodan bir parça: dosya yolu, toplam süre ve kesilen aralık. */
data class Clip(val path: String, val durationMs: Long, val startMs: Long = 0, val endMs: Long = durationMs) {
    val lengthMs: Long get() = endMs - startMs
    val trimmed: Boolean get() = startMs > 0 || endMs < durationMs
}

/**
 * Video düzenlemesi: sırayla birleştirilen klipler (her biri kendi aralığıyla) ve tümüne uygulanan döndürme,
 * ses, hız, kırpma ve isteğe bağlı arka plan müziği.
 */
data class VideoEdit(
    val clips: List<Clip>,
    val rotation: Int = 0,
    val muted: Boolean = false,
    val speed: Float = 1f,
    /** Döndürme uygulanmış görüntü üzerinde, 0..1. */
    val crop: CropRect = CropRect(),
    /** Kırpma çerçevesinin kilitli oranı (genişlik/yükseklik); null → serbest. */
    val cropAspect: Float? = null,
    val musicPath: String? = null,
    /** Renk: fotoğraf düzenleyiciyle aynı ayarlar ve filtreler. */
    val adjust: Adjust = Adjust(),
    val filter: Filter = Filter.NONE,
) {
    val colored: Boolean get() = adjust != Adjust() || filter != Filter.NONE
    val outputDurationMs: Long get() = (clips.sumOf { it.lengthMs } / speed).toLong()
    val changed: Boolean
        get() = clips.size > 1 || clips.any { it.trimmed } || rotation != 0 || muted || speed != 1f || crop != CropRect() || musicPath != null || colored

    // Döndürünce eski kırpma alanı anlamını yitirir.
    fun rotated() = copy(rotation = (rotation + 90) % 360, crop = CropRect(), cropAspect = null)

    fun withClip(index: Int, clip: Clip) = copy(clips = clips.mapIndexed { i, c -> if (i == index) clip else c })

    /** [index]'teki klibi [by] kadar kaydırır (-1 sola, +1 sağa); sınır dışıysa değişmez. */
    fun moved(index: Int, by: Int): VideoEdit {
        val to = index + by
        if (index !in clips.indices || to !in clips.indices) return this
        return copy(clips = clips.toMutableList().apply { add(to, removeAt(index)) })
    }

    /** Son klip silinemez. */
    fun removed(index: Int): VideoEdit = if (clips.size <= 1 || index !in clips.indices) this else copy(clips = clips.filterIndexed { i, _ -> i != index })
}

/** Ekranda görünen boyut: çeyrek dönüşlerde genişlik/yükseklik yer değiştirir. */
fun displaySize(width: Int, height: Int, rotation: Int): Pair<Int, Int> =
    if (rotation % 180 != 0) height to width else width to height

/** Kodlayıcılar çift boyut ister. */
fun evenSize(width: Int, height: Int): Pair<Int, Int> = (width / 2 * 2).coerceAtLeast(2) to (height / 2 * 2).coerceAtLeast(2)

/** 0..1 (y aşağı) alanı → Media3 Crop'un beklediği NDC (sol, sağ, alt, üst; y yukarı, -1..1). */
fun ndcOf(r: CropRect): FloatArray = floatArrayOf(2 * r.left - 1, 2 * r.right - 1, 1 - 2 * r.bottom, 1 - 2 * r.top)

/** "tatil.mkv" → "tatil_duzenlendi.mp4" (ya da [suffix]); varsa "_2"… */
fun editedVideoName(name: String, suffix: String = "duzenlendi", exists: (String) -> Boolean): String {
    val base = name.substringBeforeLast('.')
    var candidate = "${base}_$suffix.mp4"
    var n = 2
    while (exists(candidate)) candidate = "${base}_${suffix}_${n++}.mp4"
    return candidate
}

/**
 * Instagram'a yüklenecek boyut: kısa kenar en fazla [INSTAGRAM_SHORT_SIDE] (1080p), oran korunur, büyütülmez.
 * Instagram 1080p'nin üstünü kendisi küçültür ve bunu kötü yapar; 4K/HDR yüklemelerin bozulmasının ana nedeni bu.
 */
fun instagramVideoSize(width: Int, height: Int): Pair<Int, Int> {
    val f = minOf(1f, INSTAGRAM_SHORT_SIDE.toFloat() / minOf(width, height))
    return evenSize(Math.round(width * f), Math.round(height * f))
}

const val INSTAGRAM_SHORT_SIDE = 1080
const val INSTAGRAM_FPS = 30f
/** 1080p30 için bol bit hızı: Instagram yeniden sıkıştırırken temiz kaynaktan başlasın. */
const val INSTAGRAM_VIDEO_BITRATE = 12_000_000

/**
 * 4x5 renk matrisini (Android ColorMatrix biçimi, 0..255) [n]³ boyutlu 3B renk tablosuna çevirir:
 * tablo[r][g][b] = matrisin o renge uygulanmış hâli (ARGB). Video dışa aktarımı önizlemeyle aynı rengi verir.
 */
fun colorLutCube(m: FloatArray, n: Int = 33): Array<Array<IntArray>> {
    fun ch(i: Int, r: Float, g: Float, b: Float) =
        Math.round(m[i * 5] * r + m[i * 5 + 1] * g + m[i * 5 + 2] * b + m[i * 5 + 3] * 255f + m[i * 5 + 4]).coerceIn(0, 255)
    val step = 255f / (n - 1)
    return Array(n) { ri ->
        Array(n) { gi ->
            IntArray(n) { bi ->
                val r = ri * step; val g = gi * step; val b = bi * step
                (0xFF shl 24) or (ch(0, r, g, b) shl 16) or (ch(1, r, g, b) shl 8) or ch(2, r, g, b)
            }
        }
    }
}
