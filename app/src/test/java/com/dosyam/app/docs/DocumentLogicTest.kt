package com.dosyam.app.docs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentLogicTest {
    @Test fun types() {
        assertEquals(DocType.PDF, docTypeOf("Rapor.PDF"))
        assertEquals(DocType.WORD, docTypeOf("ödev.docx"))
        assertEquals(DocType.EXCEL, docTypeOf("bütçe.xlsx"))
        assertEquals(DocType.EXCEL, docTypeOf("eski.xls"))
        assertEquals(DocType.EXCEL, docTypeOf("veri.csv"))
        assertEquals(DocType.POWERPOINT, docTypeOf("sunum.pptx"))
        listOf("not.txt", "a.log", "a.json", "a.xml", "README.md").forEach { assertEquals(it, DocType.TEXT, docTypeOf(it)) }
        assertNull(docTypeOf("eski.doc"))
        assertNull(docTypeOf("eski.ppt"))
        assertNull(docTypeOf("film.mp4"))
    }

    @Test fun textPreview_truncatesAtLimit() {
        val (text, truncated) = decodeTextPreview("a".repeat(100).toByteArray(), limit = 10)
        assertEquals("a".repeat(10), text)
        assertTrue(truncated)
    }

    @Test fun textPreview_turkishWindows1254() {
        val (text, truncated) = decodeTextPreview("şeker ışık İzmir".toByteArray(charset("windows-1254")))
        assertEquals("şeker ışık İzmir", text)
        assertFalse(truncated)
    }

    @Test fun textPreview_cutInsideMultibyteChar_staysValid() {
        // "ş" UTF-8'de 2 bayt; sınır ortasına denk gelirse yarım karakter atılır, 1254'e düşülmez.
        val bytes = "aş".toByteArray(Charsets.UTF_8) // 3 bayt
        assertEquals("a", decodeTextPreview(bytes, limit = 2).first)
    }

    /** İnceleme 14: spec "kod" dosyalarını da metin sayıyor. */
    @Test fun codeFilesAreText() {
        listOf("a.kt", "b.py", "c.js", "kurulum.sh", "e.css", "altyazi.srt", "ayar.conf", "f.properties").forEach {
            assertEquals(it, DocType.TEXT, docTypeOf(it))
        }
    }

    /** İnceleme 8: ad uzantısız ya da tanınmıyorsa MIME türüne düşülür. */
    @Test fun mimeFallback() {
        assertEquals(DocType.PDF, docTypeFor("Fatura", "application/pdf"))
        assertEquals(DocType.WORD, docTypeFor("rapor", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
        assertEquals(DocType.TEXT, docTypeFor("notlar.xyz", "text/plain"))
        assertEquals(DocType.EXCEL, docTypeFor("veri", "text/csv"))
        assertEquals(DocType.PDF, docTypeFor("a.pdf", "application/octet-stream")) // uzantı önce gelir
        assertEquals(DocType.TEXT, docTypeFor("wg0.conf", "application/octet-stream")) // Xiaomi bilinmeyen uzantıyı böyle bildirir
        assertEquals(DocType.TEXT, docTypeFor("ayar", "text/x-config"))
        assertNull(docTypeFor("eski.doc", "application/msword"))
        assertNull(docTypeFor("bilinmeyen", null))
    }

    /** İnceleme 15: BOM'lu UTF-16 (Not Defteri "Unicode") doğru çözülür. */
    @Test fun utf16WithBom() {
        assertEquals("şeker ışık", decodeTextPreview(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "şeker ışık".toByteArray(Charsets.UTF_16LE)).first)
        assertEquals("İzmir", decodeTextPreview(byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + "İzmir".toByteArray(Charsets.UTF_16BE)).first)
    }

    /** İnceleme 6: büyük metin satırlara ve uzun satırlar parçalara bölünür (tembel liste için). */
    @Test fun splitForDisplay_linesAndLongLineChunks() {
        assertEquals(listOf("a", "bb", ""), splitForDisplay("a\nbb\n", maxChars = 10))
        assertEquals(listOf("abcd", "efgh", "ij"), splitForDisplay("abcdefghij", maxChars = 4))
        assertEquals(listOf("x", "y"), splitForDisplay("x\r\ny", maxChars = 4))
    }

    /** İnceleme 2: çok uzun PDF sayfası dev bir bitmap istemesin; yükseklik sınırlanır, oran korunur. */
    @Test fun pageBitmapSize_capsHeight() {
        assertEquals(1000 to 1415, pageBitmapSize(1000, 595, 842))
        assertEquals(400 to 8000, pageBitmapSize(1170, 100, 2000)) // 1:20 fiş
        assertEquals(1000 to 1, pageBitmapSize(1000, 5000, 1)) // en az 1 piksel
    }

    /** İnceleme 7: dışarıdan gelen yol yalnız paylaşılan depolama köklerinin altındaysa kabul edilir. */
    @Test fun pathAllowedOnlyUnderRoots() {
        val roots = listOf("/storage/emulated/0", "/storage/1234-5678")
        assertTrue(isUnderRoots("/storage/emulated/0/Download/a.pdf", roots))
        assertTrue(isUnderRoots("/storage/1234-5678/b.docx", roots))
        assertFalse(isUnderRoots("/data/data/com.dosyam.app/files/x", roots))
        assertFalse(isUnderRoots("/storage/emulated/01/a.pdf", roots)) // önek benzerliği yetmez
        assertFalse(isUnderRoots("/storage/emulated/0", roots)) // kökün kendisi dosya değil
    }

    @Test fun htmlIsHtml() {
        assertEquals(DocType.HTML, docTypeOf("sayfa.html"))
        assertEquals(DocType.HTML, docTypeOf("eski.HTM"))
        assertEquals(DocType.HTML, docTypeFor("indirilen", "text/html"))
    }
}
