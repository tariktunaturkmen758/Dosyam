package com.dosyam.app.core.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SimilarShotsTest {
    private val plane = SimilarImages.THUMB * SimilarImages.THUMB

    /** Her pikseli (r, g, b) olan küçültme. */
    private fun sig(r: Int, g: Int, b: Int, hash: Long = 0L) =
        SimilarImages.Signature(hash, IntArray(3 * plane) { i -> when (i / plane) { 0 -> r; 1 -> g; else -> b } })

    @Test fun colorfulness_grayPageIsNotEligible_colorPhotoIs() {
        assertEquals(0.0, SimilarShots.colorfulness(sig(200, 200, 200)), 0.0)
        assertEquals(40.0, SimilarShots.colorfulness(sig(180, 140, 160)), 0.0)
        assertFalse(SimilarShots.eligible(sig(210, 205, 196))) // beyaz kağıt: doygunluk 14
        assertTrue(SimilarShots.eligible(sig(150, 120, 100)))
    }

    @Test fun closeInTime_twoMinutes() {
        fun e(t: Long) = FileEntry(File("/x$t"), 1, t)
        assertTrue(SimilarShots.closeInTime(e(0), e(120_000)))
        assertFalse(SimilarShots.closeInTime(e(0), e(120_001)))
    }

    @Test fun same_looserThanCopies() {
        val a = sig(100, 80, 60)
        val pose = sig(130, 80, 60, hash = 0b11_1111_1111L) // dHash 10, bir bölge 30 farklı: kopya değil, benzer çekim
        assertFalse(SimilarImages.same(a, pose))
        assertTrue(SimilarShots.same(a, pose))
        assertFalse(SimilarShots.same(a, sig(100, 80, 60, hash = 0b111_1111_1111L))) // dHash 11
    }
}
