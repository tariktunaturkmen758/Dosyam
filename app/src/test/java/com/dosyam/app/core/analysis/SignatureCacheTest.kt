package com.dosyam.app.core.analysis

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SignatureCacheTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun sig(hash: Long) = SimilarImages.Signature(hash, IntArray(3 * SimilarImages.THUMB * SimilarImages.THUMB) { (it * 7 + hash.toInt()) and 0xFF })

    @Test fun saveThenLoad_keepsEverything_andOverwrites() {
        val file = File(tmp.root, "c.bin")
        SignatureCache.save(file, mapOf("/eski.jpg" to SignatureCache.Entry(1, 2, 3, 4, 0, listOf(sig(1)))))
        val video = SignatureCache.Entry(5_000_000, 1700, 720, 1280, 11300, listOf(sig(-1), sig(0), sig(Long.MAX_VALUE)))
        SignatureCache.save(file, mapOf("/a/ğüş.mp4" to video, "/b.jpg" to SignatureCache.Entry(9, 8, 4000, 3000, 0, listOf(sig(42)))))

        val loaded = SignatureCache.load(file)
        assertEquals(setOf("/a/ğüş.mp4", "/b.jpg"), loaded.keys)
        val v = loaded.getValue("/a/ğüş.mp4")
        assertEquals(listOf(5_000_000L, 1700L, 720L, 1280L, 11300L), listOf(v.size, v.modified, v.width.toLong(), v.height.toLong(), v.durationMs))
        assertEquals(video.sigs.map { it.hash }, v.sigs.map { it.hash })
        video.sigs.zip(v.sigs).forEach { (a, b) -> assertArrayEquals(a.thumb, b.thumb) }
    }

    @Test fun load_missingOrCorrupt_isEmpty() {
        assertTrue(SignatureCache.load(File(tmp.root, "yok.bin")).isEmpty())
        val bad = File(tmp.root, "bozuk.bin").apply { writeBytes(byteArrayOf(0, 0, 0, 1, 0, 0, 0, 5, 1)) }
        assertTrue(SignatureCache.load(bad).isEmpty())
    }

    @Test fun entry_matchesOnlySameSizeAndDate() {
        val e = SignatureCache.Entry(100, 5, 1, 1, 0, emptyList())
        assertTrue(e.matches(FileEntry(File("/x"), 100, 5)))
        assertFalse(e.matches(FileEntry(File("/x"), 100, 6)))
        assertFalse(e.matches(FileEntry(File("/x"), 101, 5)))
    }
}
