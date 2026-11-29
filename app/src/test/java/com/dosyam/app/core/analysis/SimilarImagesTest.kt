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

    @Test fun cluster_groupsCloseHashesWithSameDimensionsOnly() {
        val hashes = mapOf("a.jpg" to 0b0000L, "b.jpg" to 0b0011L, "c.jpg" to 0xFFFFL, "d.jpg" to 0b0001L)
        val dims = mapOf("a.jpg" to (1600 to 1200), "b.jpg" to (1600 to 1200), "c.jpg" to (1600 to 1200), "d.jpg" to (800 to 600))
        val items = listOf(e("a.jpg"), e("b.jpg"), e("c.jpg"), e("d.jpg"))
        val clusters = SimilarImages.cluster(items, { dims[it.file.name] }, { hashes[it.file.name] }, maxDistance = 3)
        assertEquals(listOf(setOf("a.jpg", "b.jpg")), clusters.map { c -> c.map { it.file.name }.toSet() })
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

    @Test fun scanner_findsSmallImageDuplicates_andCollectsWhatsappImages() {
        val root = kotlin.io.path.createTempDirectory().toFile()
        try {
            val wa = File(root, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images").apply { mkdirs() }
            File(wa, "IMG-20261101-WA0001.jpg").writeBytes(ByteArray(3000) { 1 })
            File(wa, "IMG-20261102-WA0044.jpg").writeBytes(ByteArray(3000) { 1 })
            val r = StorageScanner().scan(listOf(root)) // varsayılan 100 KB alt sınırı resimlere uygulanmaz
            assertEquals(1, r.sameSizeGroups.size)
            assertEquals(2, r.whatsappImages.size)
            assertEquals(1, DuplicateFinder().find(r.sameSizeGroups).size)
        } finally {
            root.deleteRecursively()
        }
    }
}
