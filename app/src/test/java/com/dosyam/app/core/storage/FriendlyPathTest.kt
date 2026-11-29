package com.dosyam.app.core.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class FriendlyPathTest {
    private val roots = listOf(
        "/storage/emulated/0" to "Dahili depolama",
        "/storage/1A2B-3C4D" to "SD kart",
    )

    @Test fun primaryVolume() =
        assertEquals("Dahili depolama › DCIM › Kamera", friendlyPath("/storage/emulated/0/DCIM/Kamera", roots))

    @Test fun volumeRootItself() = assertEquals("Dahili depolama", friendlyPath("/storage/emulated/0", roots))

    @Test fun trailingSlash() = assertEquals("Dahili depolama › Download", friendlyPath("/storage/emulated/0/Download/", roots))

    @Test fun sdCard() = assertEquals("SD kart › Filmler", friendlyPath("/storage/1A2B-3C4D/Filmler", roots))

    @Test fun samePrefixButDifferentFolderIsNotMatched() =
        assertEquals("/storage/emulated/00/x", friendlyPath("/storage/emulated/00/x", roots))

    @Test fun unknownRootStaysAsIs() = assertEquals("/data/local/tmp", friendlyPath("/data/local/tmp", roots))
}
