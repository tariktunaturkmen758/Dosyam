package com.dosyam.app.core.ops

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

class CopyEngineTest {
    @get:org.junit.Rule val turkish = com.dosyam.app.TurkishStrings()

    @get:Rule val tmp = TemporaryFolder()

    private val engine = CopyEngine(ChannelCopier())
    private val never = { false }
    private val noProgress: (OpProgress) -> Unit = {}
    private fun decide(r: ConflictResolution, all: Boolean = false): suspend (File) -> ConflictDecision = { ConflictDecision(r, all) }
    private val failOnConflict: suspend (File) -> ConflictDecision = { error("çakışma beklenmiyordu: $it") }

    private fun dir(path: String) = File(tmp.root, path).apply { mkdirs() }
    private fun file(path: String, bytes: ByteArray = Random.nextBytes(1024)) =
        File(tmp.root, path).apply { parentFile!!.mkdirs(); writeBytes(bytes) }
    private fun File.parts() = walkTopDown().filter { it.name.endsWith(".dosyam-part") }.toList()

    @Test fun copy_singleFile_preservesBytesAndMtime() = runTest {
        val src = file("kaynak/a.bin", Random.nextBytes(1 shl 20))
        src.setLastModified(1_600_000_000_000)
        val dest = dir("hedef")
        val r = engine.copy(listOf(src), dest, never, failOnConflict, noProgress)
        val out = File(dest, "a.bin")
        assertEquals(1, r.done)
        assertArrayEquals(src.readBytes(), out.readBytes())
        assertEquals(1_600_000_000_000, out.lastModified())
        assertTrue(src.exists())
    }

    @Test fun copy_folderTree_recursive() = runTest {
        file("kaynak/a/b/c.txt", "merhaba".toByteArray())
        dir("kaynak/a/bos")
        val dest = dir("hedef")
        engine.copy(listOf(File(tmp.root, "kaynak/a")), dest, never, failOnConflict, noProgress)
        assertEquals("merhaba", File(dest, "a/b/c.txt").readText())
        assertTrue(File(dest, "a/bos").isDirectory)
    }

    @Test fun copy_intoSameFolder_createsNumberedCopy() = runTest {
        val src = file("k/x.txt")
        engine.copy(listOf(src), src.parentFile!!, never, failOnConflict, noProgress)
        assertArrayEquals(src.readBytes(), File(tmp.root, "k/x (1).txt").readBytes())
    }

    @Test fun copy_folderIntoItsChild_fails() = runTest {
        val a = dir("a")
        val b = dir("a/b")
        val r = engine.copy(listOf(a), b, never, failOnConflict, noProgress)
        assertEquals("Klasör kendi içine kopyalanamaz", r.failures.single().reason)
        assertEquals(0, b.listFiles()!!.size)
    }

    @Test fun move_folderIntoItself_fails() = runTest {
        val a = dir("a")
        val r = engine.move(listOf(a), dir("a/b"), never, failOnConflict, noProgress)
        assertEquals("Klasör kendi içine kopyalanamaz", r.failures.single().reason)
        assertTrue(a.isDirectory)
    }

    @Test fun conflict_skip_keepsExisting() = runTest {
        val src = file("k/x.txt", "yeni".toByteArray())
        val dest = dir("h"); File(dest, "x.txt").writeText("eski")
        val r = engine.copy(listOf(src), dest, never, decide(ConflictResolution.SKIP), noProgress)
        assertEquals(1, r.skipped)
        assertEquals("eski", File(dest, "x.txt").readText())
    }

    @Test fun conflict_replace_overwrites() = runTest {
        val src = file("k/x.txt", "yeni".toByteArray())
        val dest = dir("h"); File(dest, "x.txt").writeText("eski")
        engine.copy(listOf(src), dest, never, decide(ConflictResolution.REPLACE), noProgress)
        assertEquals("yeni", File(dest, "x.txt").readText())
        assertTrue(dest.parts().isEmpty())
    }

    @Test fun conflict_keepBoth_numbers() = runTest {
        val src = file("k/x.txt", "yeni".toByteArray())
        val dest = dir("h"); File(dest, "x.txt").writeText("eski")
        engine.copy(listOf(src), dest, never, decide(ConflictResolution.KEEP_BOTH), noProgress)
        assertEquals("eski", File(dest, "x.txt").readText())
        assertEquals("yeni", File(dest, "x (1).txt").readText())
    }

    @Test fun conflict_replaceFolder_merges() = runTest {
        file("k/d/yeni.txt", "y".toByteArray()); file("k/d/ortak.txt", "kaynak".toByteArray())
        file("h/d/eski.txt", "e".toByteArray()); file("h/d/ortak.txt", "hedef".toByteArray())
        engine.copy(listOf(File(tmp.root, "k/d")), File(tmp.root, "h"), never, decide(ConflictResolution.REPLACE), noProgress)
        val d = File(tmp.root, "h/d")
        assertEquals(setOf("yeni.txt", "ortak.txt", "eski.txt"), d.list()!!.toSet())
        assertEquals("kaynak", File(d, "ortak.txt").readText())
    }

    @Test fun conflict_applyToAll_asksOnce() = runTest {
        val srcs = (1..3).map { file("k/$it.txt") }
        val dest = dir("h"); (1..3).forEach { File(dest, "$it.txt").writeText("eski") }
        var asked = 0
        val r = engine.copy(srcs, dest, never, { asked++; ConflictDecision(ConflictResolution.SKIP, applyToAll = true) }, noProgress)
        assertEquals(1, asked)
        assertEquals(3, r.skipped)
    }

    @Test fun insufficientSpace_writesNothing() = runTest {
        val src = file("k/a.bin", ByteArray(1 shl 20))
        val dest = dir("h")
        val r = CopyEngine(ChannelCopier(), freeSpace = { 10 }).copy(listOf(src), dest, never, failOnConflict, noProgress)
        assertTrue(r.failures.single().reason.startsWith("Yeterli boş alan yok"))
        assertEquals(0, dest.list()!!.size)
    }

    @Test fun cancel_midCopy_leavesNoPartFile() = runTest {
        val size = 20 shl 20
        val srcs = (1..3).map { file("k/$it.bin", Random.nextBytes(size)) }
        val dest = dir("h")
        var cancel = false
        val r = engine.copy(srcs, dest, { cancel }, failOnConflict) { p ->
            if (p.currentName == "2.bin" && p.bytesDone > size) cancel = true
        }
        assertTrue(r.cancelled)
        assertTrue(dest.parts().isEmpty())
        assertArrayEquals(srcs[0].readBytes(), File(dest, "1.bin").readBytes())
        assertFalse(File(dest, "2.bin").exists())
        assertFalse(File(dest, "3.bin").exists())
    }

    @Test fun missingSource_isReportedOthersContinue() = runTest {
        val ok = file("k/var.txt")
        val r = engine.copy(listOf(File(tmp.root, "k/yok.txt"), ok), dir("h"), never, failOnConflict, noProgress)
        assertEquals("Kaynak bulunamadı", r.failures.single().reason)
        assertEquals(1, r.done)
        assertTrue(File(tmp.root, "h/var.txt").exists())
    }

    @Test fun move_sameVolume_renames() = runTest {
        val src = file("k/a.txt", "içerik".toByteArray())
        val r = engine.move(listOf(src), dir("h"), never, failOnConflict, noProgress)
        assertEquals(1, r.done)
        assertFalse(src.exists())
        assertEquals("içerik", File(tmp.root, "h/a.txt").readText())
    }

    @Test fun move_fallbackCopyDelete() = runTest {
        file("k/d/a.txt", "1".toByteArray()); file("k/d/alt/b.txt", "2".toByteArray())
        val noRename = CopyEngine(ChannelCopier(), rename = { _, _ -> false })
        val r = noRename.move(listOf(File(tmp.root, "k/d")), dir("h"), never, failOnConflict, noProgress)
        assertEquals(1, r.done)
        assertFalse(File(tmp.root, "k/d").exists())
        assertEquals("1", File(tmp.root, "h/d/a.txt").readText())
        assertEquals("2", File(tmp.root, "h/d/alt/b.txt").readText())
    }

    @Test fun move_intoSameFolder_isNoop() = runTest {
        val src = file("k/a.txt")
        val r = engine.move(listOf(src), src.parentFile!!, never, failOnConflict, noProgress)
        assertEquals(1, r.skipped)
        assertTrue(src.exists())
    }

    @Test fun turkishAndEmojiNames_preserved() = runTest {
        val src = file("k/Ödev ışık 🎵.txt", "ş".toByteArray())
        engine.copy(listOf(src), dir("h"), never, failOnConflict, noProgress)
        assertEquals("ş", File(tmp.root, "h/Ödev ışık 🎵.txt").readText())
    }

    /** İnceleme bulgusu 1: birimler arası taşımada kaynak silinmeden önce hedef diske yazılmalı (fsync). */
    @Test fun move_crossVolume_syncsBeforeDeletingSource() = runTest {
        file("k/a.txt", "1".toByteArray())
        val syncs = mutableListOf<Boolean>()
        val recording = ByteCopier { src, dst, onBytes, cancelled, sync ->
            syncs += sync
            ChannelCopier().copy(src, dst, onBytes, cancelled, sync)
        }
        CopyEngine(recording, rename = { _, _ -> false }).move(listOf(File(tmp.root, "k/a.txt")), dir("h"), never, failOnConflict, noProgress)
        assertEquals(listOf(true), syncs)
        syncs.clear()
        CopyEngine(recording).copy(listOf(File(tmp.root, "h/a.txt")), dir("h2"), never, failOnConflict, noProgress)
        assertEquals(listOf(false), syncs) // düz kopyalama hızdan ödün vermez
    }

    /** İnceleme bulgusu 3: aynı işlemde aynı adlı iki kaynak taşınırken ilki ezilip kaybolmamalı. */
    @Test fun move_sameNameFromTwoFolders_keepsBoth_evenIfReplaceChosen() = runTest {
        val a = file("wa/IMG.jpg", "birinci".toByteArray())
        val b = file("sent/IMG.jpg", "ikinci".toByteArray())
        val dest = dir("h")
        val r = engine.move(listOf(a, b), dest, never, decide(ConflictResolution.REPLACE, all = true), noProgress)
        assertEquals(2, r.done)
        assertEquals(setOf("birinci", "ikinci"), dest.listFiles()!!.map { it.readText() }.toSet())
    }

    @Test fun progress_reachesTotal() = runTest {
        val srcs = listOf(file("k/a", ByteArray(3000)), file("k/b", ByteArray(5000)))
        var last: OpProgress? = null
        engine.copy(srcs, dir("h"), never, failOnConflict) { last = it }
        assertEquals(8000, last!!.totalBytes)
        assertEquals(8000, last!!.bytesDone)
        assertEquals(2, last!!.filesDone)
        assertEquals(2, last!!.totalFiles)
    }
}
