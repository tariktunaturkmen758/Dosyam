package com.dosyam.app.core.ops

import com.dosyam.app.core.vault.Vault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VaultQueueTest {
    @get:Rule val tmp = TemporaryFolder()

    private val vault by lazy { Vault(File(tmp.root, Vault.DIR_NAME), iterations = 1000) }
    private fun file(path: String, text: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText(text) }

    private fun TestScope.queue() = OperationQueue(
        engine = CopyEngine(ChannelCopier()),
        trash = Trash { tmp.root },
        scope = CoroutineScope(StandardTestDispatcher(testScheduler)),
        onTouched = {},
        clock = { testScheduler.currentTime },
        ioDispatcher = StandardTestDispatcher(testScheduler),
        vault = vault,
    )

    @Test fun folder_movesIntoVault_folderDisappears_andComesBack() = runTest {
        val q = queue()
        val key = vault.setUp("2468")
        file("Gizli/a.txt", "bir"); file("Gizli/alt/b.txt", "iki")
        q.enqueue(FileOp.MoveToVault(listOf(File(tmp.root, "Gizli")), key))
        advanceUntilIdle()
        val moved = (q.state.value as OpState.Finished).result
        assertEquals(2, moved.done)
        assertTrue(moved.failures.isEmpty())
        assertFalse(File(tmp.root, "Gizli").exists())

        q.enqueue(FileOp.RestoreFromVault(vault.list(key), key, File(tmp.root, "Download")))
        advanceUntilIdle()
        assertEquals(2, (q.state.value as OpState.Finished).result.done)
        assertEquals("iki", File(tmp.root, "Gizli/alt/b.txt").readText())
        assertTrue(vault.list(key).isEmpty())
    }

    @Test fun missingFile_isReportedAsFailure_othersStillMove() = runTest {
        val q = queue()
        val key = vault.setUp("2468")
        val ok = file("x.txt", "var")
        q.enqueue(FileOp.MoveToVault(listOf(File(tmp.root, "yok.txt"), ok), key))
        advanceUntilIdle()
        val r = (q.state.value as OpState.Finished).result
        assertEquals(1, r.done)
        assertEquals(1, r.failures.size)
        assertFalse(ok.exists())
    }
}
