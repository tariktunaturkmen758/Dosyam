package com.dosyam.app.ui.files

import org.junit.Assert.assertEquals
import org.junit.Test

class RangeSelectionTest {
    private val items = listOf("a", "b", "c", "d", "e")

    @Test fun asagiSurukleyinceAralikEklenir() =
        assertEquals(setOf("b", "c", "d"), rangeSelection(emptySet(), items, 1, 3, adding = true))

    @Test fun yukariSurukleyinceDeAralikEklenir() =
        assertEquals(setOf("b", "c", "d"), rangeSelection(emptySet(), items, 3, 1, adding = true))

    @Test fun oncekiSecimKorunur() =
        assertEquals(setOf("a", "e", "c", "d"), rangeSelection(setOf("a", "e"), items, 2, 3, adding = true))

    @Test fun geriGelinceAralikDaralir() =
        assertEquals(setOf("b"), rangeSelection(emptySet(), items, 1, 1, adding = true))

    @Test fun seciliOgedenBaslayincaAralikCikarilir() =
        assertEquals(setOf("a", "e"), rangeSelection(items.toSet(), items, 1, 3, adding = false))

    @Test fun tasanSiraKirpilir() =
        assertEquals(setOf("d", "e"), rangeSelection(emptySet(), items, 3, 99, adding = true))
}
