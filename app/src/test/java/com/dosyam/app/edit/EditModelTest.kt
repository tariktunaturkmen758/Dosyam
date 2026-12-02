package com.dosyam.app.edit

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditModelTest {
    private val identity = floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)

    @Test fun defaultsGiveIdentityMatrix() {
        assertArrayEquals(identity, colorMatrixOf(Adjust(), Filter.NONE), 1e-4f)
    }

    @Test fun brightnessShiftsOffsetsOnly() {
        val m = colorMatrixOf(Adjust(brightness = 0.5f), Filter.NONE)
        assertEquals(1f, m[0], 1e-4f)
        assertTrue(m[4] > 0f && m[9] == m[4] && m[14] == m[4])
        assertEquals(0f, m[19], 1e-4f) // alfa dokunulmaz
    }

    @Test fun grayscaleRowsAreEqual() {
        val m = colorMatrixOf(Adjust(), Filter.MONO)
        for (c in 0..2) {
            assertEquals(m[c], m[5 + c], 1e-4f)
            assertEquals(m[c], m[10 + c], 1e-4f)
        }
    }

    @Test fun warmthRaisesRedLowersBlue() {
        val m = colorMatrixOf(Adjust(warmth = 1f), Filter.NONE)
        assertTrue(m[0] > 1f)
        assertTrue(m[12] < 1f)
    }

    @Test fun concatIsMatrixProductWithOffsets() {
        val scale2 = floatArrayOf(2f, 0f, 0f, 0f, 0f, 0f, 2f, 0f, 0f, 0f, 0f, 0f, 2f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
        val plus10 = identity.copyOf().also { it[4] = 10f; it[9] = 10f; it[14] = 10f }
        // önce +10, sonra ×2 → offset 20
        val m = concat(scale2, plus10)
        assertEquals(2f, m[0], 1e-4f)
        assertEquals(20f, m[4], 1e-4f)
    }

    @Test fun historyUndoRedo() {
        val h = History(EditState())
        h.push(EditState(rotation = 90))
        h.push(EditState(rotation = 180))
        assertEquals(180, h.current.rotation)
        assertTrue(h.undo()); assertEquals(90, h.current.rotation)
        assertTrue(h.redo()); assertEquals(180, h.current.rotation)
        h.undo(); h.push(EditState(flipH = true))
        assertFalse(h.redo()) // yeni değişiklik ileriyi siler
        h.undo(); h.undo()
        assertFalse(h.undo())
        assertEquals(EditState(), h.current)
    }

    @Test fun rotateKeepsQuarterTurns() {
        assertEquals(270, EditState().rotatedLeft().rotation)
        assertEquals(0, EditState(rotation = 270).rotatedRight().rotation)
    }

    @Test fun cropForAspectIsCenteredAndFits() {
        // 4000x3000 görüntüde 1:1 → yükseklik tam, genişlik 0.75
        val r = cropForAspect(4000, 3000, 1f)
        assertEquals(0.125f, r.left, 1e-4f); assertEquals(0.875f, r.right, 1e-4f)
        assertEquals(0f, r.top, 1e-4f); assertEquals(1f, r.bottom, 1e-4f)
        assertEquals(CropRect(), cropForAspect(4000, 3000, null))
    }

    @Test fun dragCornerRespectsBoundsAndMinimum() {
        val r = dragCorner(CropRect(), Corner.TOP_LEFT, dx = -0.3f, dy = 0.95f, aspect = null, imageAspect = 1f)
        assertEquals(0f, r.left, 1e-4f) // sınır dışına çıkmaz
        assertTrue(r.bottom - r.top >= MIN_CROP - 1e-4f)
    }

    @Test fun dragCornerKeepsAspect() {
        // kare görüntü, 1:1 oran: köşe sürüklenince kare kalır
        val r = dragCorner(CropRect(), Corner.BOTTOM_RIGHT, dx = -0.4f, dy = -0.1f, aspect = 1f, imageAspect = 1f)
        assertEquals(r.right - r.left, r.bottom - r.top, 1e-4f)
    }

    @Test fun moveCropStaysInside() {
        val r = moveCrop(CropRect(0.5f, 0.5f, 0.9f, 0.9f), dx = 0.5f, dy = -0.8f)
        assertEquals(1f, r.right, 1e-4f); assertEquals(0f, r.top, 1e-4f)
        assertEquals(0.4f, r.right - r.left, 1e-4f)
    }

    @Test fun editedNameAvoidsCollisions() {
        val taken = setOf("tatil_duzenlendi.jpg", "tatil_duzenlendi_2.jpg")
        assertEquals("tatil_duzenlendi_3.jpg", editedName("tatil.jpg") { it in taken })
        assertEquals("ekran_duzenlendi.png", editedName("ekran.png") { false })
        assertEquals("foto_duzenlendi.jpg", editedName("foto.heic") { false }) // HEIC → JPEG kaydedilir
    }

    @Test fun instagramFotoAdiVeBoyutu() {
        assertEquals("foto_instagram.jpg", editedName("foto.png", "instagram", "jpg") { false })
        assertEquals(1080 to 1440, instagramPhotoSize(3000, 4000))
        assertEquals(800 to 600, instagramPhotoSize(800, 600)) // küçük olan büyütülmez
    }
}
