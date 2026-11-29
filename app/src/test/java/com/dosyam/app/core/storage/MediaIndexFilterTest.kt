package com.dosyam.app.core.storage

import com.dosyam.app.core.model.FileItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class MediaIndexFilterTest {
    private fun item(path: String) = File(path).let { FileItem(it, it.name, false, 1, 0) }
    private val trash = item("/storage/emulated/0/.Dosyam_Cop/123-0")
    private val hidden = item("/storage/emulated/0/.gizli/a.jpg")
    private val hiddenFile = item("/storage/emulated/0/DCIM/.thumb.jpg")
    private val normal = item("/storage/emulated/0/DCIM/a.jpg")
    private val all = listOf(trash, hidden, hiddenFile, normal)

    @Test fun hidesHiddenAndTrash() = assertEquals(listOf(normal), filterVisible(all, showHidden = false))

    @Test fun showHiddenStillHidesTrash() =
        assertEquals(listOf(hidden, hiddenFile, normal), filterVisible(all, showHidden = true))
}
