package com.dosyam.app.edit

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEditLogicTest {
    private fun clip(name: String, ms: Long = 10_000) = Clip("/v/$name.mp4", ms)

    @Test fun ndcOfFullAndCentered() {
        assertArrayEquals(floatArrayOf(-1f, 1f, -1f, 1f), ndcOf(CropRect()), 1e-4f)
        // sol-üst çeyrek: x -1..0, y (yukarı pozitif) 0..1
        assertArrayEquals(floatArrayOf(-1f, 0f, 0f, 1f), ndcOf(CropRect(0f, 0f, 0.5f, 0.5f)), 1e-4f)
    }

    @Test fun displaySizeSwapsOnQuarterTurns() {
        assertEquals(1920 to 1080, displaySize(1920, 1080, 0))
        assertEquals(1080 to 1920, displaySize(1920, 1080, 90))
        assertEquals(1080 to 1920, displaySize(1920, 1080, 270))
        assertEquals(1920 to 1080, displaySize(1920, 1080, 180))
    }

    @Test fun outputDurationSumsTrimmedClipsAndAppliesSpeed() {
        val e = VideoEdit(listOf(clip("a", 100_000).copy(startMs = 10_000, endMs = 70_000), clip("b", 20_000)), speed = 2f)
        assertEquals(40_000L, e.outputDurationMs) // (60 + 20) / 2
    }

    @Test fun changedOnlyWhenSomethingDiffers() {
        assertFalse(VideoEdit(listOf(clip("a"))).changed)
        assertTrue(VideoEdit(listOf(clip("a").copy(endMs = 4000))).changed)
        assertTrue(VideoEdit(listOf(clip("a")), muted = true).changed)
        assertTrue(VideoEdit(listOf(clip("a")), crop = CropRect(0.1f, 0.1f, 0.9f, 0.9f)).changed)
        assertTrue(VideoEdit(listOf(clip("a"), clip("b"))).changed)
        assertTrue(VideoEdit(listOf(clip("a")), musicPath = "/m/sarki.mp3").changed)
    }

    @Test fun rotationCyclesAndResetsCrop() {
        val e = VideoEdit(listOf(clip("a")), crop = CropRect(0.2f, 0.2f, 0.8f, 0.8f), cropAspect = 1f).rotated()
        assertEquals(90, e.rotation)
        assertEquals(CropRect(), e.crop)
        assertNull(e.cropAspect)
        assertEquals(0, VideoEdit(listOf(clip("a")), rotation = 270).rotated().rotation)
    }

    @Test fun clipsCanBeMovedAndRemovedButNeverEmpty() {
        val e = VideoEdit(listOf(clip("a"), clip("b"), clip("c")))
        assertEquals(listOf("b", "a", "c"), e.moved(0, 1).clips.map { it.path.substringAfterLast('/').removeSuffix(".mp4") })
        assertEquals(e, e.moved(0, -1)) // sınır dışı: değişmez
        assertEquals(2, e.removed(1).clips.size)
        val single = VideoEdit(listOf(clip("a")))
        assertEquals(single, single.removed(0))
    }

    @Test fun editedVideoNameIsMp4() {
        assertEquals("tatil_duzenlendi.mp4", editedVideoName("tatil.mkv") { false })
        assertEquals("tatil_duzenlendi_2.mp4", editedVideoName("tatil.mp4") { it == "tatil_duzenlendi.mp4" })
    }

    @Test fun evenSizeForEncoder() {
        assertEquals(1080 to 1920, evenSize(1081, 1921))
        assertEquals(2 to 2, evenSize(1, 1))
    }

    @Test fun renkTablosuKimlikteRengiDegistirmez() {
        val identity = floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
        val cube = colorLutCube(identity, 3) // 0, 127.5, 255
        assertEquals(0xFF000000.toInt(), cube[0][0][0])
        assertEquals(0xFFFF0000.toInt(), cube[2][0][0]) // [r][g][b]
        assertEquals(0xFF00FF00.toInt(), cube[0][2][0])
        assertEquals(0xFF0000FF.toInt(), cube[0][0][2])
        assertEquals(0xFF808080.toInt(), cube[1][1][1])
    }

    @Test fun renkTablosuFiltreyiUygular() {
        val mono = colorMatrixOf(Adjust(), Filter.MONO)
        val c = colorLutCube(mono, 2)[1][0][0] // saf kırmızı → gri
        val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
        assertEquals(r, g); assertEquals(g, b)
        assertEquals(54, r) // 0.2126 * 255
    }

    @Test fun renkDegisiklikSayilir() {
        assertTrue(VideoEdit(listOf(clip("a")), filter = Filter.SEPIA).changed)
        assertTrue(VideoEdit(listOf(clip("a")), adjust = Adjust(brightness = 0.2f)).changed)
        assertFalse(VideoEdit(listOf(clip("a"))).colored)
    }

    @Test fun instagramVideoBoyutu() {
        assertEquals(1080 to 1920, instagramVideoSize(2160, 3840)) // 4K dikey → 1080p
        assertEquals(1920 to 1080, instagramVideoSize(3840, 2160))
        assertEquals(720 to 1280, instagramVideoSize(720, 1280)) // büyütülmez
        assertEquals(1080 to 1350, instagramVideoSize(1728, 2160)) // 4:5
    }

    @Test fun instagramAdi() =
        assertEquals("tatil_instagram.mp4", editedVideoName("tatil.mov", "instagram") { false })
}
