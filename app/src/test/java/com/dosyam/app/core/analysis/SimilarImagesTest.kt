package com.dosyam.app.core.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SimilarImagesTest {
    private fun e(name: String, size: Long = 100, modified: Long = 0) = FileEntry(File("/s/$name"), size, modified)

    @Test fun dHash_brighterLeftSetsBit() {
        val gray = IntArray(72) { i -> 255 - (i % 9) * 10 } // her satır soldan sağa kararır
        assertEquals(-1L, SimilarImages.dHash(gray)) // 64 bitin hepsi 1
        assertEquals(0L, SimilarImages.dHash(IntArray(72) { 7 }))
    }

    @Test fun cluster_groupsCloseHashesWithSameAspectRatio_evenAtDifferentResolutions() {
        // d: aynı fotoğrafın HD gönderimi (aynı en-boy oranı, farklı çözünürlük); e: dikey, oranı farklı.
        val hashes = mapOf("a.jpg" to 0b0000L, "b.jpg" to 0b0011L, "c.jpg" to 0xFFFFL, "d.jpg" to 0b0001L, "e.jpg" to 0L)
        val dims = mapOf(
            "a.jpg" to (1600 to 1200), "b.jpg" to (1600 to 1200), "c.jpg" to (1600 to 1200),
            "d.jpg" to (4000 to 3000), "e.jpg" to (1200 to 1600),
        )
        val items = listOf(e("a.jpg"), e("b.jpg"), e("c.jpg"), e("d.jpg"), e("e.jpg"))
        val clusters = SimilarImages.cluster(items, { dims[it.file.name] }, { hashes[it.file.name] }, maxDistance = 3)
        assertEquals(listOf(setOf("a.jpg", "b.jpg", "d.jpg")), clusters.map { c -> c.map { it.file.name }.toSet() })
    }

    @Test fun cluster_toleratesRoundingInDownscaledSize() {
        // 4080x3072 kameradan WhatsApp 1600x1205 yapar: oran birebir aynı değil.
        val dims = mapOf("orj.jpg" to (4080 to 3072), "wa.jpg" to (1600 to 1205))
        val clusters = SimilarImages.cluster(listOf(e("orj.jpg"), e("wa.jpg")), { dims[it.file.name] }, { 5L })
        assertEquals(1, clusters.size)
    }

    @Test fun cluster_hashesOnlyImagesWithAnAspectRatioNeighbour() {
        val dims = mapOf("a.jpg" to (100 to 100), "b.jpg" to (1600 to 900), "c.jpg" to (100 to 300))
        val hashed = mutableListOf<String>()
        SimilarImages.cluster(listOf(e("a.jpg"), e("b.jpg"), e("c.jpg")), { dims[it.file.name] }, { hashed += it.file.name; 0L })
        assertEquals(emptyList<String>(), hashed)
    }

    @Test fun boxDownscale_averagesWholeRegion() {
        // 18x16 → 9x8: her çıktı pikseli 2x2 bloğun ortalaması.
        val gray = IntArray(18 * 16) { i -> if ((i % 18 + i / 18) % 2 == 0) 200 else 100 }
        assertTrue(SimilarImages.boxDownscale(gray, 18, 16).all { it == 150 })
    }

    @Test fun hashOfDownscaled_isStableUnderPixelNoise() {
        // Aynı resim, piksellerine küçük sıkıştırma gürültüsü eklenmiş kopyası: özet aynı kalmalı.
        val w = 90
        val h = 80
        val base = IntArray(w * h) { i -> ((i % w) / 10 * 37 + (i / w) / 10 * 91) % 200 + 20 } // her bölge farklı parlaklıkta
        val rnd = java.util.Random(1)
        val noisy = IntArray(base.size) { i -> (base[i] + rnd.nextInt(41) - 20).coerceIn(0, 255) }
        val a = SimilarImages.dHash(SimilarImages.boxDownscale(base, w, h))
        val b = SimilarImages.dHash(SimilarImages.boxDownscale(noisy, w, h))
        assertTrue(SimilarImages.distance(a, b) <= 3)
    }

    @Test fun merge_keepsEachFileInOneGroup_andMarksBridgedGroupsSimilar() {
        val a = e("IMG-WA0001.jpg", 50_000)
        val b = e("IMG-WA0007.jpg", 50_000)
        val c = e("IMG-WA0020.jpg", 80_000)
        val x = e("x.pdf", 10)
        val y = e("y.pdf", 10)
        val merged = SimilarImages.merge(
            exact = listOf(DuplicateGroup(listOf(a, b)), DuplicateGroup(listOf(x, y))),
            similar = listOf(listOf(b, c)),
        )
        assertEquals(2, merged.size)
        val photos = merged.single { g -> g.files.any { it == a } }
        assertEquals(setOf(a, b, c), photos.files.toSet())
        assertTrue(photos.similar)
        assertFalse(merged.single { g -> g.files.any { it == x } }.similar)
    }

    @Test fun similarGroup_keepsLargestAndCountsRealSavings() {
        val g = DuplicateGroup(listOf(e("k.jpg", 40, modified = 1), e("b.jpg", 90, modified = 5)), similar = true)
        assertEquals("b.jpg", g.suggestedKeep.file.name)
        assertEquals(40L, g.wastedBytes)
    }

    @Test fun scanner_findsSmallImageDuplicates_andCollectsAllImages() {
        val root = kotlin.io.path.createTempDirectory().toFile()
        try {
            val wa = File(root, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images").apply { mkdirs() }
            File(wa, "IMG-20261101-WA0001.jpg").writeBytes(ByteArray(3000) { 1 })
            File(wa, "IMG-20261102-WA0044.jpg").writeBytes(ByteArray(3000) { 1 })
            File(root, "DCIM/Camera").mkdirs()
            File(root, "DCIM/Camera/IMG_20261103.jpg").writeBytes(ByteArray(5000) { 2 })
            File(root, "Pictures/.thumbnails").mkdirs()
            File(root, "Pictures/.thumbnails/123.jpg").writeBytes(ByteArray(700) { 3 })
            File(root, "Download/belge.pdf").apply { parentFile!!.mkdirs() }.writeBytes(ByteArray(10))
            val r = StorageScanner().scan(listOf(root)) // varsayılan 100 KB alt sınırı resimlere uygulanmaz
            assertEquals(1, r.sameSizeGroups.size)
            assertEquals(3, r.images.size) // WhatsApp dışındaki resimler de (galeriye kaydedilenler)
            assertEquals(1, DuplicateFinder().find(r.sameSizeGroups).size)
        } finally {
            root.deleteRecursively()
        }
    }
}
