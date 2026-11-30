package com.dosyam.app.core.pdf

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.ParcelFileDescriptor
import com.dosyam.app.core.ops.OperationCancelledException
import com.dosyam.app.core.util.uniqueName
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import java.io.File
import java.io.IOException

/** Bir sayfanın yeni belgedeki yeri: kaynak sayfa numarası (0'dan) ve eklenecek döndürme (90'ın katı). */
data class PageEdit(val index: Int, val rotate: Int = 0)

/**
 * PDF araçları. Birleştirme, bölme ve sayfa düzenleme sayfaları resme çevirmez (kayıpsız, metin seçilebilir kalır).
 * Hiçbiri asıl dosyanın üzerine yazmaz; çıktı her zaman yeni bir dosyadır. Hata/iptalde yarım çıktı silinir.
 */
class PdfTools(context: Context) {
    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    fun pageCount(pdf: File): Int = load(pdf).use { it.numberOfPages }

    /** [inputs]'u sırayla tek PDF'te birleştirir. */
    fun merge(inputs: List<File>, out: File, cancelled: () -> Boolean = { false }, progress: (Int, Int) -> Unit = { _, _ -> }) = writing(out) {
        if (inputs.size < 2) throw IOException(str(R.string.pdf_err_merge_two))
        inputs.forEach { load(it).close() } // şifreli/bozuk dosyayı baştan yakala
        val m = PDFMergerUtility()
        inputs.forEach { m.addSource(it) }
        m.destinationFileName = out.path
        progress(0, 1)
        if (cancelled()) throw OperationCancelledException()
        m.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())
        progress(1, 1)
    }

    /** [pages] sırasıyla (döndürmeleriyle) yeni bir PDF yazar: bölme, silme, sıralama, döndürme hepsi bu. */
    fun rebuild(input: File, pages: List<PageEdit>, out: File, cancelled: () -> Boolean = { false }, progress: (Int, Int) -> Unit = { _, _ -> }) = writing(out) {
        if (pages.isEmpty()) throw IOException(str(R.string.pdf_err_one_page))
        load(input).use { src ->
            PDDocument().use { dst ->
                pages.forEachIndexed { i, edit ->
                    if (cancelled()) throw OperationCancelledException()
                    val page = dst.importPage(src.getPage(edit.index))
                    page.rotation = ((page.rotation + edit.rotate) % 360 + 360) % 360
                    progress(i + 1, pages.size)
                }
                dst.save(out)
            }
        }
    }

    /** Her sayfayı ayrı PDF olarak [outDir]'e yazar; oluşan dosyaları döndürür. */
    fun splitAll(input: File, outDir: File, cancelled: () -> Boolean = { false }, progress: (Int, Int) -> Unit = { _, _ -> }): List<File> {
        val base = input.nameWithoutExtension
        val n = pageCount(input)
        val outs = ArrayList<File>()
        try {
            for (i in 0 until n) {
                if (cancelled()) throw OperationCancelledException()
                val out = File(outDir, uniqueName("$base - ${i + 1}.pdf", false) { File(outDir, it).exists() })
                rebuild(input, listOf(PageEdit(i)), out)
                outs += out
                progress(i + 1, n)
            }
        } catch (e: Throwable) {
            outs.forEach { it.delete() }
            throw e
        }
        return outs
    }

    /**
     * Resimlerden PDF: her resim bir sayfa, sayfa resmin oranında (A4 genişliğinde). EXIF yönü uygulanır.
     * [document] true ise taranmış kâğıt için siyah-beyaz ve yüksek karşıtlık.
     */
    fun imagesToPdf(images: List<File>, out: File, document: Boolean = false, cancelled: () -> Boolean = { false }, progress: (Int, Int) -> Unit = { _, _ -> }) = writing(out) {
        if (images.isEmpty()) throw IOException(str(R.string.pdf_err_one_image))
        PDDocument().use { doc ->
            images.forEachIndexed { i, f ->
                if (cancelled()) throw OperationCancelledException()
                val bmp = loadImage(f, document)
                try {
                    val img = JPEGFactory.createFromImage(doc, bmp, 0.85f)
                    val w = PDRectangle.A4.width
                    val h = w * bmp.height / bmp.width
                    val page = PDPage(PDRectangle(w, h))
                    doc.addPage(page)
                    PDPageContentStream(doc, page).use { it.drawImage(img, 0f, 0f, w, h) }
                } finally {
                    bmp.recycle()
                }
                progress(i + 1, images.size)
            }
            doc.save(out)
        }
    }

    /** Her sayfayı JPEG olarak [outDir]'e çizer (yaklaşık 150 dpi). */
    fun pdfToImages(input: File, outDir: File, cancelled: () -> Boolean = { false }, progress: (Int, Int) -> Unit = { _, _ -> }): List<File> {
        if (!outDir.isDirectory && !outDir.mkdirs()) throw IOException(str(R.string.err_mkdir, outDir.name))
        val outs = ArrayList<File>()
        try {
            ParcelFileDescriptor.open(input, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { r ->
                    val base = input.nameWithoutExtension
                    for (i in 0 until r.pageCount) {
                        if (cancelled()) throw OperationCancelledException()
                        r.openPage(i).use { page ->
                            val scale = 150f / 72f
                            val w = (page.width * scale).toInt().coerceAtMost(3000)
                            val h = (page.height.toLong() * w / page.width).toInt()
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            val out = File(outDir, "$base - ${i + 1}.jpg")
                            out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                            bmp.recycle()
                            outs += out
                        }
                        progress(i + 1, r.pageCount)
                    }
                }
            }
        } catch (e: SecurityException) {
            outs.forEach { it.delete() }
            throw IOException(str(R.string.pdf_err_encrypted))
        } catch (e: Throwable) {
            outs.forEach { it.delete() }
            throw e
        }
        return outs
    }

    private fun load(f: File): PDDocument = try {
        PDDocument.load(f, MemoryUsageSetting.setupTempFileOnly())
    } catch (e: InvalidPasswordException) {
        throw IOException(str(R.string.pdf_err_encrypted_name, f.name))
    } catch (e: IOException) {
        throw IOException(str(R.string.pdf_err_read, f.name), e)
    }

    private inline fun writing(out: File, block: () -> Unit) {
        if (out.exists()) throw IOException(str(R.string.err_target_exists, out.name))
        try {
            block()
        } catch (e: Throwable) {
            out.delete()
            throw e
        }
    }

    /** Resmi en fazla ~A4 300 dpi boyutunda çözer, EXIF yönünü uygular. */
    private fun loadImage(f: File, document: Boolean): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        if (bounds.outWidth <= 0) throw IOException(str(R.string.err_read_image, f.name))
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        var bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw IOException(str(R.string.err_read_image, f.name))
        val degrees = runCatching {
            when (ExifInterface(f.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)
        if (degrees != 0) {
            val r = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(degrees.toFloat()) }, true)
            if (r !== bmp) bmp.recycle()
            bmp = r
        }
        if (document) {
            val out = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
            // Gri ton + karşıtlık: kâğıt beyazlaşır, yazı koyulaşır.
            val gray = ColorMatrix().apply { setSaturation(0f) }
            val c = 1.6f
            val t = (1f - c) * 128f + 20f
            gray.postConcat(ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f)))
            Canvas(out).drawBitmap(bmp, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(gray) })
            bmp.recycle()
            bmp = out
        }
        return bmp
    }

    private companion object {
        const val MAX_SIDE = 2480
    }
}
