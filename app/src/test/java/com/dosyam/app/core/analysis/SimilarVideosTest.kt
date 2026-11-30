package com.dosyam.app.core.analysis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimilarVideosTest {
    private fun meta(ms: Long) = SimilarVideos.Meta(720, 1280, ms)

    /** Her kanalda her pikseli [offset] kadar kaydırılmış küçük resim: blok farkı tam [offset] olur. */
    private fun sig(hash: Long, offset: Int = 0) = SimilarImages.Signature(hash, IntArray(3 * SimilarImages.THUMB * SimilarImages.THUMB) { 100 + offset })

    @Test fun compatible_onlyNearlyEqualDurations() {
        assertTrue(SimilarVideos.compatible(meta(11300), meta(11333))) // ölçülen kopya: 33 ms
        assertFalse(SimilarVideos.compatible(meta(2995), meta(3065))) // ayrı çekimler: 70 ms
    }

    @Test fun same_looserThanPhotos() {
        val a = listOf(sig(0L), sig(0L))
        val recompressed = listOf(sig(0b111111L), sig(0L, offset = 11)) // dHash 6, blok farkı 11
        assertFalse(SimilarImages.same(a[0], recompressed[0])) // fotoğraf eşiğiyle kopya sayılmaz
        assertTrue(SimilarVideos.same(a, recompressed))
        assertFalse(SimilarVideos.same(a, listOf(sig(0b1111111L), sig(0L)))) // dHash 7
        assertFalse(SimilarVideos.same(a, listOf(sig(0L), sig(0L, offset = 12)))) // blok farkı 12
        assertFalse(SimilarVideos.same(a, listOf(sig(0L)))) // kare sayısı farklı
    }
}
