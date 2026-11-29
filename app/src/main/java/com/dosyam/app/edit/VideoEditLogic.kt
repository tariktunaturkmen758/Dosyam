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
) {
    val outputDurationMs: Long get() = (clips.sumOf { it.lengthMs } / speed).toLong()
    val changed: Boolean
        get() = clips.size > 1 || clips.any { it.trimmed } || rotation != 0 || muted || speed != 1f || crop != CropRect() || musicPath != null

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

/** "tatil.mkv" → "tatil_duzenlendi.mp4"; varsa "_2"… */
fun editedVideoName(name: String, exists: (String) -> Boolean): String {
    val base = name.substringBeforeLast('.')
    var candidate = "${base}_duzenlendi.mp4"
    var n = 2
    while (exists(candidate)) candidate = "${base}_duzenlendi_${n++}.mp4"
    return candidate
}
