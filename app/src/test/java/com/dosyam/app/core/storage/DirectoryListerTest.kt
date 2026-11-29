package com.dosyam.app.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DirectoryListerTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun setup(): File {
        val root = tmp.newFolder("kok")
        File(root, "a.txt").writeText("abc")
        File(root, ".gizli").writeText("x")
        File(root, "alt").mkdir()
        File(root, "alt/1").writeText("1")
        File(root, "alt/2").writeText("2")
        return root
    }

    @Test fun hidesHiddenByDefault() {
        val items = listDirectory(setup(), showHidden = false)!!
        assertEquals(setOf("a.txt", "alt"), items.map { it.name }.toSet())
    }

    @Test fun showsHiddenWhenAsked() {
        assertEquals(3, listDirectory(setup(), showHidden = true)!!.size)
    }

    @Test fun reportsSizeAndChildCount() {
        val items = listDirectory(setup(), showHidden = false)!!.associateBy { it.name }
        assertEquals(3L, items.getValue("a.txt").size)
        assertEquals(2, items.getValue("alt").childCount)
        assertEquals(true, items.getValue("alt").isDirectory)
    }

    @Test fun trashFolderNeverListed() {
        val root = setup()
        File(root, ".Dosyam_Cop").mkdir()
        assertEquals(false, listDirectory(root, showHidden = true)!!.any { it.name == ".Dosyam_Cop" })
    }

    @Test fun missingFolderIsNull() = assertNull(listDirectory(File(tmp.root, "yok"), showHidden = false))

    @Test fun walkAllFiles_findsNestedFilesSkippingHiddenTrashAndAndroidData() {
        val root = setup()
        File(root, "Download/Telegram").mkdirs()
        File(root, "Download/Telegram/vpn.conf").writeText("[Interface]")
        File(root, ".gizliKlasor").mkdir()
        File(root, ".gizliKlasor/x.jpg").writeText("x")
        File(root, ".Dosyam_Cop").mkdir()
        File(root, ".Dosyam_Cop/silinen.txt").writeText("x")
        File(root, "Android/data/paket").mkdirs()
        File(root, "Android/data/paket/ozel.txt").writeText("x")
        val names = walkAllFiles(listOf(root)).map { it.name }.toSet()
        assertEquals(setOf("a.txt", "1", "2", "vpn.conf"), names)
    }
}
