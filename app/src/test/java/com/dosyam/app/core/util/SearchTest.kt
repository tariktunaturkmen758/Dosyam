package com.dosyam.app.core.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    @Test fun upperAscii() = assertTrue(matchesQuery("DOSYA.pdf", "dosya"))
    @Test fun englishI() = assertTrue(matchesQuery("FILE.txt", "file"))
    @Test fun dottedCapitalI() = assertTrue(matchesQuery("İzmir.jpg", "izmir"))
    @Test fun dotlessI() = assertTrue(matchesQuery("Işık.jpg", "ışık"))
    @Test fun upperQuery() = assertTrue(matchesQuery("ışık.jpg", "IŞIK"))
    @Test fun sDoesNotMatchSCedilla() = assertFalse(matchesQuery("Işık.jpg", "isik"))
    @Test fun emptyQueryMatchesAll() = assertTrue(matchesQuery("anything", ""))
    @Test fun noMatch() = assertFalse(matchesQuery("rapor.pdf", "fatura"))
}
