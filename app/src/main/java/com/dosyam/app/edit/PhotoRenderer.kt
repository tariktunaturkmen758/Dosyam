package com.dosyam.app.edit

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.ColorSpace
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.media.ExifInterface
import java.io.File

/** [EditState]'i bitmap'e uygular. Önizleme ve kaydetme aynı kodu kullanır. */
object PhotoRenderer {

    /** Dosyayı en fazla [maxPixels] piksele küçülterek açar ve EXIF yönünü uygular. */
    fun decode(file: File, maxPixels: Int, srgb: Boolean = false): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (bounds.outWidth.toLong() * bounds.outHeight / (sample.toLong() * sample) > maxPixels) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply {
            inSampleSize = sample
            // Geniş renk (Display P3) fotoğraflar sRGB'ye çevrilir; Instagram P3'ü soluk gösterir.
            if (srgb) inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
        })
            ?: error(str(R.string.image_open_failed_short))
        val orientation = runCatching {
            ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            else -> return bmp
        }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true).also { if (it !== bmp) bmp.recycle() }
    }

    /** Döndürme ve çevirme (kırpmasız). */
    fun oriented(src: Bitmap, s: EditState): Bitmap {
        if (s.rotation == 0 && !s.flipH && !s.flipV) return src
        val m = Matrix().apply {
            postScale(if (s.flipH) -1f else 1f, if (s.flipV) -1f else 1f)
            postRotate(s.rotation.toFloat())
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    fun cropped(src: Bitmap, c: CropRect): Bitmap {
        if (c == CropRect()) return src
        val x = (c.left * src.width).toInt().coerceIn(0, src.width - 1)
        val y = (c.top * src.height).toInt().coerceIn(0, src.height - 1)
        val w = (c.width * src.width).toInt().coerceIn(1, src.width - x)
        val h = (c.height * src.height).toInt().coerceIn(1, src.height - y)
        return Bitmap.createBitmap(src, x, y, w, h)
    }

    /** Çizgiler ve yazılar; tuval [w]x[h] boyutundaki son görüntü. */
    fun drawOverlays(canvas: Canvas, w: Float, h: Float, strokes: List<Stroke>, texts: List<TextItem>) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        strokes.forEach { s ->
            paint.color = s.color.toInt(); paint.strokeWidth = s.width * w
            val path = Path()
            s.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x * w, p.y * h) else path.lineTo(p.x * w, p.y * h) }
            if (s.points.size == 1) path.lineTo(s.points[0].x * w + 0.1f, s.points[0].y * h)
            canvas.drawPath(path, paint)
        }
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        texts.forEach { t ->
            tp.color = t.color.toInt(); tp.textSize = t.size * w
            tp.setShadowLayer(tp.textSize * 0.08f, 0f, tp.textSize * 0.04f, 0x99000000.toInt())
            canvas.drawText(t.text, t.x * w, t.y * h - (tp.ascent() + tp.descent()) / 2, tp)
        }
    }

    /** Tüm düzenlemeyi uygulanmış yeni bitmap. */
    fun render(src: Bitmap, s: EditState): Bitmap {
        val geo = cropped(oriented(src, s), s.crop)
        val out = Bitmap.createBitmap(geo.width, geo.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(geo, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(colorMatrixOf(s.adjust, s.filter)) })
        if (geo !== src) geo.recycle()
        drawOverlays(canvas, out.width.toFloat(), out.height.toFloat(), s.strokes, s.texts)
        return out
    }

    /** Instagram boyutuna küçültür: önce yarıya yarıya (kenarlar tırtıklanmasın), sonra tam boyuta. */
    fun instagramScaled(src: Bitmap): Bitmap {
        val (w, h) = instagramPhotoSize(src.width, src.height)
        if (w == src.width) return src
        var cur = src
        while (cur.width / 2 >= w) {
            val half = Bitmap.createScaledBitmap(cur, cur.width / 2, cur.height / 2, true)
            if (cur !== src) cur.recycle()
            cur = half
        }
        return Bitmap.createScaledBitmap(cur, w, h, true).also { if (cur !== src && cur !== it) cur.recycle() }
    }

    /** Kaydeder; çekim tarihi gibi temel EXIF bilgilerini [original]'den taşır (yön artık piksellere işlendi). */
    fun save(bitmap: Bitmap, target: File, original: File) {
        val png = target.extension.equals("png", true)
        target.outputStream().use { bitmap.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it) }
        if (!png) runCatching {
            val from = ExifInterface(original.path)
            val to = ExifInterface(target.path)
            listOf(ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME, ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL,
                ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF, ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF)
                .forEach { tag -> from.getAttribute(tag)?.let { to.setAttribute(tag, it) } }
            to.saveAttributes()
        }
    }
}
