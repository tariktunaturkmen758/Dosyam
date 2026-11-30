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

    private fun close(hashes: Map<String, Long>) = { x: FileEntry, y: FileEntry ->
        SimilarImages.distance(hashes.getValue(x.file.name), hashes.getValue(y.file.name)) <= 3
    }

    @Test fun cluster_groupsSameImageWithSameAspectRatio_evenAtDifferentResolutions() {
        // d: aynı fotoğrafın HD gönderimi (aynı en-boy oranı, farklı çözünürlük); e: dikey, oranı farklı.
        val hashes = mapOf("a.jpg" to 0b0000L, "b.jpg" to 0b0011L, "c.jpg" to 0xFFFFL, "d.jpg" to 0b0001L, "e.jpg" to 0L)
        val dims = mapOf(
            "a.jpg" to (1600 to 1200), "b.jpg" to (1600 to 1200), "c.jpg" to (1600 to 1200),
            "d.jpg" to (4000 to 3000), "e.jpg" to (1200 to 1600),
        )
        val items = listOf(e("a.jpg", 300), e("b.jpg", 100), e("c.jpg", 100), e("d.jpg", 900), e("e.jpg", 100))
        val clusters = SimilarImages.cluster(items, { dims[it.file.name] }, { it.size }, close(hashes))
        assertEquals(listOf(listOf("d.jpg", "a.jpg", "b.jpg")), clusters.map { c -> c.map { it.file.name } })
    }

    @Test fun cluster_toleratesRoundingInDownscaledSize() {
        // 4080x3072 kameradan WhatsApp 1600x1205 yapar: oran birebir aynı değil.
        val dims = mapOf("orj.jpg" to (4080 to 3072), "wa.jpg" to (1600 to 1205))
        val clusters = SimilarImages.cluster(listOf(e("orj.jpg"), e("wa.jpg")), { dims[it.file.name] }, { it.size }, { _, _ -> true })
        assertEquals(1, clusters.size)
    }

    @Test fun cluster_comparesOnlyAspectRatioNeighbours() {
        val dims = mapOf("a.jpg" to (100 to 100), "b.jpg" to (1600 to 900), "c.jpg" to (100 to 300))
        var calls = 0
        SimilarImages.cluster(listOf(e("a.jpg"), e("b.jpg"), e("c.jpg")), { dims[it.file.name] }, { it.size }, { _, _ -> calls++; true })
        assertEquals(0, calls)
    }

    @Test fun cluster_membersMatchTheKeptFileDirectly_noChains() {
        // b, a'ya yakın; c, b'ye yakın ama a'dan uzak: c a'nın grubuna zincirle girmemeli.
        val hashes = mapOf("a.jpg" to 0L, "b.jpg" to 0b111L, "c.jpg" to 0b111111L)
        val items = listOf(e("a.jpg", 300), e("b.jpg", 200), e("c.jpg", 100))
        val clusters = SimilarImages.cluster(items, { 4 to 3 }, { it.size }, close(hashes))
        assertEquals(listOf(listOf("a.jpg", "b.jpg")), clusters.map { c -> c.map { it.file.name } })
    }

    @Test fun cluster_respectsCompatible() {
        // Videolarda süresi farklı olanlar hiç karşılaştırılmaz.
        val items = listOf(e("a.mp4", 2), e("b.mp4", 1))
        val clusters = SimilarImages.cluster(items, { 16 to 9 }, { it.size }, same = { _, _ -> true }, compatible = { _, _ -> false })
        assertTrue(clusters.isEmpty())
    }

    @Test fun worstBlockDiff_catchesLocalChange_ignoresSlightOverallShift() {
        val n = SimilarImages.THUMB * SimilarImages.THUMB * 3
        val base = IntArray(n) { 100 }
        assertEquals(3.0, SimilarImages.worstBlockDiff(base, IntArray(n) { 103 }), 0.001)
        // Tek bir 4x4 bloğun yalnız kırmızısı 120 artmış (ör. fosforlu kalemle işaretleme): bloğun ortalaması 40.
        val marked = base.copyOf()
        for (y in 0 until 4) for (x in 0 until 4) marked[y * SimilarImages.THUMB + x] += 120
        assertEquals(40.0, SimilarImages.worstBlockDiff(base, marked), 0.001)
    }

    @Test fun same_requiresBothHashAndColour() {
        val n = SimilarImages.THUMB * SimilarImages.THUMB * 3
        val gray = SimilarImages.Signature(0L, IntArray(n) { 128 })
        assertTrue(SimilarImages.same(gray, SimilarImages.Signature(0b11L, IntArray(n) { 130 })))
        // Özetleri aynı ama renkleri bambaşka iki düz resim (yazı tahtası ile gece gökyüzü).
        assertFalse(SimilarImages.same(gray, SimilarImages.Signature(0L, IntArray(n) { 30 })))
        assertFalse(SimilarImages.same(gray, SimilarImages.Signature(0xFFL, IntArray(n) { 128 })))
    }

    @Test fun signatureOf_pixels_buildsThumbAndHash() {
        val w = 64
        val h = 48
        val argb = IntArray(w * h) { i -> if (i % w < w / 2) 0xFFFFFFFF.toInt() else 0xFF000000.toInt() }
        val sig = SimilarImages.signatureOf(argb, w, h)!!
        assertEquals(SimilarImages.THUMB * SimilarImages.THUMB * 3, sig.thumb.size)
        assertEquals(255, sig.thumb[0])
        assertEquals(0, sig.thumb[SimilarImages.THUMB - 1])
        assertEquals(null, SimilarImages.signatureOf(IntArray(16 * 16), 16, 16))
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
