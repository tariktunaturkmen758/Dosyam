package com.dosyam.app.core.pdf

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.pdmodel.PDDocument
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PdfToolsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "pdftest")
    private val tools = PdfTools(context)

    @Before fun setUp() { dir.deleteRecursively(); dir.mkdirs() }
    @After fun tearDown() { dir.deleteRecursively() }

    private fun image(name: String, w: Int, h: Int, color: Int): File {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        return File(dir, name).apply { outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
    }

    private fun threePagePdf(): File {
        val out = File(dir, "uc.pdf")
        tools.imagesToPdf(listOf(image("a.jpg", 600, 800, Color.RED), image("b.jpg", 800, 600, Color.GREEN), image("c.jpg", 500, 500, Color.BLUE)), out)
        return out
    }

    @Test fun imagesToPdf_onePagePerImage_withImageAspect() {
        val pdf = threePagePdf()
        assertEquals(3, tools.pageCount(pdf))
        PDDocument.load(pdf).use { d ->
            val p = d.getPage(1).mediaBox
            assertEquals(600f / 800f, p.height / p.width, 0.01f)
        }
    }

    @Test fun rebuild_reordersDropsAndRotates_withoutTouchingOriginal() {
        val pdf = threePagePdf()
        val before = pdf.readBytes()
        val out = File(dir, "yeni.pdf")
        tools.rebuild(pdf, listOf(PageEdit(2), PageEdit(0, rotate = 90)), out)
        assertTrue(before.contentEquals(pdf.readBytes()))
        PDDocument.load(out).use { d ->
            assertEquals(2, d.numberOfPages)
            assertEquals(0, d.getPage(0).rotation)
            assertEquals(90, d.getPage(1).rotation)
            // Birinci sayfa eski üçüncü (kare) sayfa.
            assertEquals(1f, d.getPage(0).mediaBox.height / d.getPage(0).mediaBox.width, 0.01f)
        }
    }

    @Test fun merge_concatenatesInOrder() {
        val a = threePagePdf()
        val b = File(dir, "tek.pdf").also { tools.imagesToPdf(listOf(image("d.jpg", 300, 300, Color.BLACK)), it) }
        val out = File(dir, "birlesik.pdf")
        tools.merge(listOf(b, a), out)
        assertEquals(4, tools.pageCount(out))
    }

    @Test fun splitAll_andPdfToImages_makeOneFilePerPage() {
        val pdf = threePagePdf()
        val parts = tools.splitAll(pdf, dir)
        assertEquals(listOf("uc - 1.pdf", "uc - 2.pdf", "uc - 3.pdf"), parts.map { it.name })
        parts.forEach { assertEquals(1, tools.pageCount(it)) }
        val imgs = tools.pdfToImages(pdf, File(dir, "resimler"))
        assertEquals(3, imgs.size)
        assertTrue(imgs.all { it.length() > 0 })
    }

    @Test fun existingTarget_isNeverOverwritten() {
        val pdf = threePagePdf()
        val out = File(dir, "var.pdf").apply { writeText("dokunma") }
        assertTrue(runCatching { tools.rebuild(pdf, listOf(PageEdit(0)), out) }.isFailure)
        assertEquals("dokunma", out.readText())
    }

    @Test fun badPdf_failsAndLeavesNoOutput() {
        val bad = File(dir, "bozuk.pdf").apply { writeText("pdf degil") }
        val out = File(dir, "cikti.pdf")
        assertTrue(runCatching { tools.rebuild(bad, listOf(PageEdit(0)), out) }.isFailure)
        assertFalse(out.exists())
    }
}
