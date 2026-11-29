package com.dosyam.app.core.ops

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TrashTest {
    @get:Rule val tmp = TemporaryFolder()

    private val day = 24L * 60 * 60 * 1000
    private val trash by lazy { Trash { tmp.root } }
    private fun file(path: String, text: String = "veri") =
        File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText(text) }

    @Test fun moveToTrash_removesOriginal_andListsEntry() {
        val f = file("Belgeler/rapor.txt")
        trash.moveToTrash(f, now = 1000)
        assertFalse(f.exists())
        val e = trash.list(listOf(tmp.root)).single()
        assertEquals(f.path, e.originalPath)
        assertEquals(1000, e.deletedAt)
        assertEquals(4, e.size)
        assertTrue(File(tmp.root, "${Trash.DIR_NAME}/.nomedia").exists())
    }

    @Test fun restore_returnsToOriginalPlace() {
        val f = file("Belgeler/rapor.txt", "içerik")
        val e = trash.moveToTrash(f)
        val back = trash.restore(e)
        assertEquals(f.path, back.path)
        assertEquals("içerik", back.readText())
        assertFalse(e.infoFile.exists())
        assertTrue(trash.list(listOf(tmp.root)).isEmpty())
    }

    @Test fun restore_whenNameTaken_addsNumber() {
        val f = file("a/x.txt", "eski")
        val e = trash.moveToTrash(f)
        file("a/x.txt", "yeni")
        val back = trash.restore(e)
        assertEquals("x (1).txt", back.name)
        assertEquals("eski", back.readText())
    }

    @Test fun restore_recreatesMissingParent() {
        val f = file("silinecek/alt/x.txt")
        val e = trash.moveToTrash(f)
        File(tmp.root, "silinecek").deleteRecursively()
        assertTrue(trash.restore(e).exists())
    }

    @Test fun folder_roundTrip_keepsContents() {
        file("d/a.txt", "1"); file("d/alt/b.txt", "2")
        val e = trash.moveToTrash(File(tmp.root, "d"))
        assertTrue(e.isDirectory)
        assertEquals(2, e.size)
        trash.restore(e)
        assertEquals("2", File(tmp.root, "d/alt/b.txt").readText())
    }

    @Test fun purge_deletesOnlyOlderThan30Days() {
        trash.moveToTrash(file("eski.txt"), now = 0)
        trash.moveToTrash(file("yeni.txt"), now = 30 * day)
        val removed = trash.purgeOlderThan(listOf(tmp.root), now = 31 * day + 1)
        assertEquals(1, removed)
        assertEquals(listOf("yeni.txt"), trash.list(listOf(tmp.root)).map { File(it.originalPath).name })
    }

    @Test fun list_newestFirst() {
        trash.moveToTrash(file("1.txt"), now = 10)
        trash.moveToTrash(file("2.txt"), now = 20)
        assertEquals(listOf(20L, 10L), trash.list(listOf(tmp.root)).map { it.deletedAt })
    }

    @Test fun deletePermanently_removesBoth() {
        val e = trash.moveToTrash(file("x.txt"))
        trash.deletePermanently(e)
        assertFalse(e.trashedFile.exists())
        assertFalse(e.infoFile.exists())
    }

    @Test fun sameNameTwiceAtSameTime_bothKept() {
        trash.moveToTrash(file("a/x.txt"), now = 5)
        trash.moveToTrash(file("b/x.txt"), now = 5)
        assertEquals(2, trash.list(listOf(tmp.root)).size)
    }

    @Test fun entriesWithoutInfo_areIgnored() {
        trash.moveToTrash(file("x.txt"))
        File(tmp.root, "${Trash.DIR_NAME}/yetim.bin").writeText("?")
        assertEquals(1, trash.list(listOf(tmp.root)).size)
    }

    @Test fun turkishEmojiName_roundTrip() {
        val f = file("Ödev ışık 🎵.txt")
        trash.restore(trash.moveToTrash(f))
        assertTrue(File(tmp.root, "Ödev ışık 🎵.txt").exists())
    }
}
