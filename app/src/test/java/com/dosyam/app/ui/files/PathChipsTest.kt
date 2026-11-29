package com.dosyam.app.ui.files

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class PathChipsTest {
    private val root = File("/storage/emulated/0")

    @Test fun rootOnly() =
        assertEquals(listOf("Dahili depolama" to root), pathChips(root, root, "Dahili depolama"))

    @Test fun nestedFolders() {
        val dir = File(root, "DCIM/Kamera")
        assertEquals(
            listOf("Dahili depolama" to root, "DCIM" to File(root, "DCIM"), "Kamera" to dir),
            pathChips(dir, root, "Dahili depolama"),
        )
    }

    @Test fun dirOutsideRoot_showsOnlyItself() {
        val other = File("/mnt/usb/Belgeler")
        assertEquals(listOf("Belgeler" to other), pathChips(other, root, "Dahili depolama"))
    }
}
