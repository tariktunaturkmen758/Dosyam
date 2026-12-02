package com.dosyam.app.edit

import org.junit.Assert.assertEquals
import org.junit.Test

class UpscalerTest {
    @Test fun karolarKenariKaplar() {
        assertEquals(listOf(0), tileCores(50)) // karodan küçük fotoğraf tek karo
        assertEquals(listOf(0, 112), tileCores(113))
        assertEquals(listOf(0, 112, 224), tileCores(300))
    }

    @Test fun cikti16MpUstuneCikmaz() {
        assertEquals(listOf(2, 4), upscaleFactors(1000, 1000)) // 4 MP / 16 MP
        assertEquals(listOf(2), upscaleFactors(1600, 1200)) // 4× = 30 MP
        assertEquals(emptyList<Int>(), upscaleFactors(4000, 3000))
    }
}
