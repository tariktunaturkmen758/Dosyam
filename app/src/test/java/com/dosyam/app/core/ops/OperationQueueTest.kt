package com.dosyam.app.core.ops

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OperationQueueTest {
    @get:org.junit.Rule val turkish = com.dosyam.app.TurkishStrings()

    @get:Rule val tmp = TemporaryFolder()

    private val touched = mutableListOf<File>()
    private fun file(path: String, text: String = "veri") = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText(text) }
    private fun dir(path: String) = File(tmp.root, path).apply { mkdirs() }

    private fun TestScope.queue() = OperationQueue(
        engine = CopyEngine(ChannelCopier()),
        trash = Trash { tmp.root },
        // backgroundScope işleri advanceUntilIdle ile koşmaz; aynı zamanlayıcıda ayrı bir kapsam kullan.
        scope = CoroutineScope(StandardTestDispatcher(testScheduler)),
        onTouched = { touched += it },
        clock = { testScheduler.currentTime },
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    @Test fun twoCopies_runInOrder_andFinish() = runTest {
        val q = queue()
        val a = file("k/a.txt"); val b = file("k/b.txt")
        val dest = dir("h")
        q.enqueue(FileOp.Copy(listOf(a), dest))
        q.enqueue(FileOp.Copy(listOf(b), dest))
        advanceUntilIdle()
        val s = q.state.value as OpState.Finished
        assertEquals(FileOp.Copy(listOf(b), dest), s.op)
        assertTrue(File(dest, "a.txt").exists() && File(dest, "b.txt").exists())
        assertTrue(touched.any { it.name == "a.txt" })
    }

    @Test fun conflict_waitsForDecision() = runTest {
        val q = queue()
        val src = file("k/x.txt", "yeni")
        val dest = dir("h"); File(dest, "x.txt").writeText("eski")
        q.enqueue(FileOp.Copy(listOf(src), dest))
        advanceUntilIdle()
        assertTrue(q.state.value is OpState.Running)
        val pending = q.conflict.value
        assertNotNull(pending)
        assertEquals("x.txt", pending!!.existing.name)
        pending.decide(ConflictDecision(ConflictResolution.REPLACE))
        advanceUntilIdle()
        assertNull(q.conflict.value)
        assertEquals(1, (q.state.value as OpState.Finished).result.done)
        assertEquals("yeni", File(dest, "x.txt").readText())
    }

    @Test fun cancelWhileWaiting_finishesCancelled() = runTest {
        val q = queue()
        val src = file("k/x.txt", "yeni")
        val dest = dir("h"); File(dest, "x.txt").writeText("eski")
        q.enqueue(FileOp.Copy(listOf(src), dest))
        advanceUntilIdle()
        q.cancelCurrent()
        advanceUntilIdle()
        assertTrue((q.state.value as OpState.Finished).result.cancelled)
        assertEquals("eski", File(dest, "x.txt").readText())
    }

    @Test fun moveToTrash_thenRestore() = runTest {
        val q = queue()
        val f = file("Belgeler/a.txt")
        q.enqueue(FileOp.MoveToTrash(listOf(f)))
        advanceUntilIdle()
        assertFalse(f.exists())
        val entry = Trash { tmp.root }.list(listOf(tmp.root)).single()
        q.enqueue(FileOp.Restore(listOf(entry)))
        advanceUntilIdle()
        assertTrue(f.exists())
    }

    @Test fun deletePermanently_removesTree() = runTest {
        val q = queue()
        file("d/a.txt"); file("d/alt/b.txt")
        q.enqueue(FileOp.DeletePermanently(listOf(File(tmp.root, "d"))))
        advanceUntilIdle()
        assertFalse(File(tmp.root, "d").exists())
        assertEquals(1, (q.state.value as OpState.Finished).result.done)
    }

    @Test fun compressAndExtract() = runTest {
        val q = queue()
        val f = file("k/a.txt", "zipli")
        val zip = File(tmp.root, "a.zip")
        q.enqueue(FileOp.Compress(listOf(f), zip))
        q.enqueue(FileOp.Extract(zip, dir("cikti")))
        advanceUntilIdle()
        assertEquals("zipli", File(tmp.root, "cikti/a/a.txt").readText())
    }

    @Test fun dismissFinished_returnsToIdle() = runTest {
        val q = queue()
        q.enqueue(FileOp.Copy(listOf(file("k/a.txt")), dir("h")))
        advanceUntilIdle()
        q.dismissFinished()
        assertEquals(OpState.Idle, q.state.value)
    }

    /** İnceleme bulgusu 2: ZIP hedef adı çalışma anında belirlenmeli; arada oluşan dosyanın üzerine yazılmamalı. */
    @Test fun compress_doesNotOverwriteFileCreatedAfterEnqueue() = runTest {
        val q = queue()
        val src = file("k/a.txt", "zipli")
        val target = File(tmp.root, "k/Tatil.zip")
        q.enqueue(FileOp.Compress(listOf(src), target))
        target.writeText("ASIL ARSIV") // kuyruk çalışmadan önce başka bir işlem bu adı aldı
        advanceUntilIdle()
        assertEquals("ASIL ARSIV", target.readText())
        assertTrue(File(tmp.root, "k/Tatil (1).zip").exists())
    }

    /** İnceleme bulgusu 4: eski diyalogdan gelen ikinci cevap yeni çakışmayı silmemeli (kuyruk kilitlenir). */
    @Test fun staleDecision_doesNotDropNextConflict() = runTest {
        val q = queue()
        val srcs = listOf(file("k/1.txt"), file("k/2.txt"))
        val dest = dir("h"); File(dest, "1.txt").writeText("eski"); File(dest, "2.txt").writeText("eski")
        q.enqueue(FileOp.Copy(srcs, dest))
        advanceUntilIdle()
        val first = q.conflict.value!!
        first.decide(ConflictDecision(ConflictResolution.SKIP))
        advanceUntilIdle()
        val second = q.conflict.value
        assertNotNull(second)
        first.decide(ConflictDecision(ConflictResolution.SKIP)) // aynı karede gelen ikinci dokunuş
        assertEquals(second, q.conflict.value)
        second!!.decide(ConflictDecision(ConflictResolution.SKIP))
        advanceUntilIdle()
        assertEquals(2, (q.state.value as OpState.Finished).result.skipped)
    }

    @Test fun cancel_unblocksPendingConflictEvenAfterStaleDecision() = runTest {
        val q = queue()
        val srcs = listOf(file("k/1.txt"), file("k/2.txt"))
        val dest = dir("h"); File(dest, "1.txt").writeText("eski"); File(dest, "2.txt").writeText("eski")
        q.enqueue(FileOp.Copy(srcs, dest))
        advanceUntilIdle()
        val first = q.conflict.value!!
        first.decide(ConflictDecision(ConflictResolution.SKIP))
        advanceUntilIdle()
        first.decide(ConflictDecision(ConflictResolution.SKIP))
        q.cancelCurrent()
        advanceUntilIdle()
        assertTrue((q.state.value as OpState.Finished).result.cancelled)
    }

    /** Beklenmeyen bir istisna kuyruğu öldürmemeli; işlem hatayla bitmeli, sonraki işlemler çalışmalı. */
    @Test fun unexpectedException_finishesWithFailure_andQueueContinues() = runTest {
        val boom = ByteCopier { _, _, _, _, _ -> throw IllegalStateException("beklenmeyen") }
        val q = OperationQueue(
            engine = CopyEngine(boom), trash = Trash { tmp.root },
            scope = CoroutineScope(StandardTestDispatcher(testScheduler)), onTouched = {},
            clock = { testScheduler.currentTime }, ioDispatcher = StandardTestDispatcher(testScheduler),
        )
        q.enqueue(FileOp.Copy(listOf(file("k/a.txt")), dir("h")))
        val f = file("k/b.txt")
        q.enqueue(FileOp.MoveToTrash(listOf(f)))
        advanceUntilIdle()
        assertFalse(f.exists())
        assertTrue(q.state.value is OpState.Finished)
    }

    @Test fun statusLine_byteOps() {
        val op = FileOp.Copy(emptyList(), tmp.root)
        val r = OpState.Running(op, OpProgress(450, 1000, 0, 2, "a"), 257_000_000.0, 12, 0)
        assertEquals("%45 | 245,1 MB/s | 12 sn kaldı", r.statusLine())
        assertEquals("%45 | 245,1 MB/s", r.copy(etaSeconds = null).statusLine())
        assertEquals("Hazırlanıyor…", r.copy(progress = OpProgress(0, 0, 0, 0, "")).statusLine())
    }

    @Test fun statusLine_itemOps() {
        val r = OpState.Running(FileOp.MoveToTrash(emptyList()), OpProgress(3, 10, 3, 10, "a"), 5.0, 1, 0)
        assertEquals("3 / 10", r.statusLine())
    }

    @Test fun summaryTexts() {
        val ok = OpResult(12, 0, emptyList(), false, emptyList())
        assertEquals("12 öğe kopyalandı", ok.summary(FileOp.Copy(emptyList(), tmp.root)))
        assertEquals("3 öğe çöp kutusuna taşındı", ok.copy(done = 3).summary(FileOp.MoveToTrash(emptyList())))
        val err = ok.copy(done = 1, failures = listOf(OpFailure("a", "x"), OpFailure("b", "y")))
        assertEquals("1 öğe taşındı, 2 hata", err.summary(FileOp.Move(emptyList(), tmp.root)))
        assertEquals("İşlem iptal edildi", ok.copy(cancelled = true).summary(FileOp.Copy(emptyList(), tmp.root)))
    }
}
