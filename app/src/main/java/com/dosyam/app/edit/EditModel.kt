package com.dosyam.app.edit

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str

/**
 * Fotoğraf düzenlemenin saf modeli: düzenleme bir [EditState] değeridir; önizleme ve kaydetme aynı değeri
 * uygular. Koordinatlar 0..1 aralığında (görüntü boyutundan bağımsız).
 */

/** Kırpma alanı: döndürülmüş/çevrilmiş görüntü üzerinde, 0..1. */
data class CropRect(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f) {
    val width get() = right - left
    val height get() = bottom - top
}

/** Ayarlar, her biri -1..1 (0 = değişiklik yok). */
data class Adjust(val brightness: Float = 0f, val contrast: Float = 0f, val saturation: Float = 0f, val warmth: Float = 0f)

data class Point(val x: Float, val y: Float)

/** Fırça çizgisi; [width] görüntü genişliğine oran. Koordinatlar son (kırpılmış) görüntüde. */
data class Stroke(val points: List<Point>, val color: Long, val width: Float)

/** Yazı; ([x], [y]) merkez, [size] görüntü genişliğine oran. */
data class TextItem(val text: String, val x: Float, val y: Float, val color: Long, val size: Float)

enum class Filter(val labelRes: Int) {
    NONE(R.string.filter_none), MONO(R.string.filter_mono), SEPIA(R.string.filter_sepia), VIVID(R.string.filter_vivid), WARM(R.string.filter_warm),
    COOL(R.string.filter_cool), FADE(R.string.filter_fade), VINTAGE(R.string.filter_vintage), DRAMA(R.string.filter_drama),
    ;

    val label: String get() = str(labelRes)
}

data class EditState(
    val rotation: Int = 0,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val crop: CropRect = CropRect(),
    val adjust: Adjust = Adjust(),
    val filter: Filter = Filter.NONE,
    val strokes: List<Stroke> = emptyList(),
    val texts: List<TextItem> = emptyList(),
) {
    // Döndürünce eski kırpma alanı anlamını yitirir: sıfırlanır.
    fun rotatedLeft() = copy(rotation = (rotation + 270) % 360, crop = CropRect())
    fun rotatedRight() = copy(rotation = (rotation + 90) % 360, crop = CropRect())
}

/** Geri al / yinele. Yeni bir değişiklik "ileri" geçmişi siler. */
class History(initial: EditState, private val limit: Int = 50) {
    private val states = mutableListOf(initial)
    private var index = 0
    val current: EditState get() = states[index]
    val canUndo get() = index > 0
    val canRedo get() = index < states.size - 1

    fun push(state: EditState) {
        if (state == current) return
        while (states.size > index + 1) states.removeAt(states.size - 1)
        states.add(state)
        if (states.size > limit) states.removeAt(0)
        index = states.size - 1
    }

    fun undo(): Boolean = canUndo.also { if (it) index-- }
    fun redo(): Boolean = canRedo.also { if (it) index++ }
}

// ---- Renk matrisleri (4x5, satır öncelikli; Android ColorMatrix ile aynı biçim) ----

private val IDENTITY = floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)

/** [a] ∘ [b]: önce [b], sonra [a] uygulanır. */
fun concat(a: FloatArray, b: FloatArray): FloatArray {
    val r = FloatArray(20)
    for (i in 0..3) {
        for (j in 0..4) {
            var sum = if (j == 4) a[i * 5 + 4] else 0f
            for (k in 0..3) sum += a[i * 5 + k] * b[k * 5 + j]
            r[i * 5 + j] = sum
        }
    }
    return r
}

private fun saturation(s: Float): FloatArray {
    val lr = 0.2126f * (1 - s); val lg = 0.7152f * (1 - s); val lb = 0.0722f * (1 - s)
    return floatArrayOf(lr + s, lg, lb, 0f, 0f, lr, lg + s, lb, 0f, 0f, lr, lg, lb + s, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
}

private fun brightness(b: Float): FloatArray = IDENTITY.copyOf().also { val o = b * 80f; it[4] = o; it[9] = o; it[14] = o }

private fun contrast(c: Float): FloatArray {
    val s = 1f + c * 0.6f
    val o = 128f * (1f - s)
    return floatArrayOf(s, 0f, 0f, 0f, o, 0f, s, 0f, 0f, o, 0f, 0f, s, 0f, o, 0f, 0f, 0f, 1f, 0f)
}

private fun warmth(w: Float): FloatArray = IDENTITY.copyOf().also { it[0] = 1f + 0.15f * w; it[12] = 1f - 0.15f * w }

private val SEPIA = floatArrayOf(
    0.393f, 0.769f, 0.189f, 0f, 0f, 0.349f, 0.686f, 0.168f, 0f, 0f, 0.272f, 0.534f, 0.131f, 0f, 0f, 0f, 0f, 0f, 1f, 0f,
)

private fun mix(a: FloatArray, b: FloatArray, t: Float) = FloatArray(20) { a[it] * (1 - t) + b[it] * t }

private fun chain(vararg ms: FloatArray): FloatArray = ms.fold(IDENTITY) { acc, m -> concat(m, acc) }

private fun filterMatrix(f: Filter): FloatArray = when (f) {
    Filter.NONE -> IDENTITY
    Filter.MONO -> saturation(0f)
    Filter.SEPIA -> SEPIA
    Filter.VIVID -> chain(contrast(0.3f), saturation(1.45f))
    Filter.WARM -> chain(warmth(0.7f), saturation(1.1f))
    Filter.COOL -> chain(warmth(-0.7f), saturation(0.95f))
    Filter.FADE -> chain(saturation(0.7f), contrast(-0.35f), brightness(0.15f))
    Filter.VINTAGE -> chain(mix(IDENTITY, SEPIA, 0.55f), contrast(-0.2f), brightness(0.08f))
    Filter.DRAMA -> chain(contrast(0.6f), saturation(0.75f), brightness(-0.1f))
}

/** Önce filtre, sonra kullanıcının ayarları. */
fun colorMatrixOf(adjust: Adjust, filter: Filter): FloatArray = chain(
    filterMatrix(filter),
    warmth(adjust.warmth),
    saturation(1f + adjust.saturation),
    contrast(adjust.contrast),
    brightness(adjust.brightness),
)

// ---- Kırpma ----

const val MIN_CROP = 0.1f

/** Görüntünün ortasında, [ratio] (genişlik/yükseklik) oranında en büyük alan; null → tüm görüntü. */
fun cropForAspect(imageW: Int, imageH: Int, ratio: Float?): CropRect {
    if (ratio == null) return CropRect()
    val imageAspect = imageW.toFloat() / imageH
    return if (ratio < imageAspect) {
        val w = ratio / imageAspect
        CropRect((1 - w) / 2, 0f, (1 + w) / 2, 1f)
    } else {
        val h = imageAspect / ratio
        CropRect(0f, (1 - h) / 2, 1f, (1 + h) / 2)
    }
}

enum class Corner(val isLeft: Boolean, val isTop: Boolean) { TOP_LEFT(true, true), TOP_RIGHT(false, true), BOTTOM_LEFT(true, false), BOTTOM_RIGHT(false, false) }

/**
 * Köşeyi sürükler; karşı köşe sabit. Sınır içinde kalır, en az [MIN_CROP]; [aspect] (piksel genişlik/yükseklik)
 * verilmişse oran korunur. [imageAspect] görüntünün genişlik/yükseklik oranı.
 */
fun dragCorner(r: CropRect, corner: Corner, dx: Float, dy: Float, aspect: Float?, imageAspect: Float): CropRect {
    val ax = if (corner.isLeft) r.right else r.left
    val ay = if (corner.isTop) r.bottom else r.top
    val x = ((if (corner.isLeft) r.left else r.right) + dx).coerceIn(0f, 1f)
    val y = ((if (corner.isTop) r.top else r.bottom) + dy).coerceIn(0f, 1f)
    val maxW = if (corner.isLeft) ax else 1f - ax
    val maxH = if (corner.isTop) ay else 1f - ay
    var w = (if (corner.isLeft) ax - x else x - ax).coerceIn(MIN_CROP.coerceAtMost(maxW), maxW)
    var h = (if (corner.isTop) ay - y else y - ay).coerceIn(MIN_CROP.coerceAtMost(maxH), maxH)
    if (aspect != null) {
        h = w * imageAspect / aspect
        if (h > maxH) { h = maxH; w = h * aspect / imageAspect }
    }
    val left = if (corner.isLeft) ax - w else ax
    val top = if (corner.isTop) ay - h else ay
    return CropRect(left, top, left + w, top + h)
}

/** Kırpma alanını boyutunu koruyarak taşır, görüntünün dışına çıkarmaz. */
fun moveCrop(r: CropRect, dx: Float, dy: Float): CropRect {
    val mx = dx.coerceIn(-r.left, 1f - r.right)
    val my = dy.coerceIn(-r.top, 1f - r.bottom)
    return CropRect(r.left + mx, r.top + my, r.right + mx, r.bottom + my)
}

// ---- Kaydetme ----

/** PNG ise PNG, diğer her şey JPEG kaydedilir. */
fun savedExtension(name: String): String = if (name.substringAfterLast('.', "").equals("png", true)) "png" else "jpg"

/** "tatil.jpg" → "tatil_duzenlendi.jpg" (ya da [suffix], [ext]); varsa "_2", "_3"… */
fun editedName(name: String, suffix: String = "duzenlendi", ext: String = savedExtension(name), exists: (String) -> Boolean): String {
    val base = name.substringBeforeLast('.')
    var candidate = "${base}_$suffix.$ext"
    var n = 2
    while (exists(candidate)) candidate = "${base}_${suffix}_${n++}.$ext"
    return candidate
}

/** Instagram fotoğraf genişliği: üstünü Instagram kendisi (kötü) küçültür. */
const val INSTAGRAM_PHOTO_WIDTH = 1080

/** Instagram için boyut: genişlik en fazla [INSTAGRAM_PHOTO_WIDTH], oran korunur, büyütülmez. */
fun instagramPhotoSize(width: Int, height: Int): Pair<Int, Int> {
    if (width <= INSTAGRAM_PHOTO_WIDTH) return width to height
    return INSTAGRAM_PHOTO_WIDTH to Math.round(height * INSTAGRAM_PHOTO_WIDTH.toFloat() / width).coerceAtLeast(1)
}
