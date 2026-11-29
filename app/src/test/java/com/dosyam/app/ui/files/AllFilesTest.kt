package com.dosyam.app.ui.files

import com.dosyam.app.core.model.Category
import com.dosyam.app.core.model.FileItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.io.File

class AllFilesTest {
    private fun item(path: String, modified: Long, dir: Boolean = false) = FileItem(File(path), File(path).name, dir, 1, modified)

    @Test fun merge_newestFirst_noDuplicates_noFolders() {
        val indexed = listOf(item("/s/a.jpg", 10), item("/s/Klasor", 99, dir = true), item("/s/b.pdf", 30))
        val walked = listOf(item("/s/a.jpg", 10), item("/s/vpn.conf", 20))
        val merged = mergeNewestFirst(indexed, walked) { true }
        assertEquals(listOf("b.pdf", "vpn.conf", "a.jpg"), merged.map { it.name })
    }

    @Test fun merge_dropsWalkOnlyFilesThatNoLongerExist() {
        val merged = mergeNewestFirst(emptyList(), listOf(item("/s/silindi.conf", 5), item("/s/duruyor.conf", 4))) { it.name == "duruyor.conf" }
        assertEquals(listOf("duruyor.conf"), merged.map { it.name })
    }

    @Test fun locationKeys_differPerFolderAndList() {
        val a = locationKey(ListSource.Folder(File("/s/DCIM")))
        val b = locationKey(ListSource.Folder(File("/s/Download")))
        assertNotEquals(a, b)
        assertNotEquals(locationKey(ListSource.OfCategory(Category.IMAGES)), locationKey(ListSource.Recent))
    }
}
