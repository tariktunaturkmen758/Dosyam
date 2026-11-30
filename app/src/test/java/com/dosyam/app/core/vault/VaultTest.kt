package com.dosyam.app.core.vault

import com.dosyam.app.core.ops.OperationCancelledException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

class VaultTest {
    @get:org.junit.Rule val turkish = com.dosyam.app.TurkishStrings()

    @get:Rule val tmp = TemporaryFolder()

    // Testler hızlı olsun diye az tur; gerçek kasada 150 000.
    private val vault by lazy { Vault(File(tmp.root, Vault.DIR_NAME), thumbnailer = { if (it.extension == "jpg") byteArrayOf(1, 2, 3) else null }, iterations = 1000) }
    private fun file(path: String, bytes: ByteArray) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeBytes(bytes) }

    @Test fun setUp_thenUnlock_withRightPinOnly() {
        assertFalse(vault.isSetUp())
        vault.setUp("2468")
        assertTrue(vault.isSetUp())
        assertNotNull(vault.unlock("2468"))
        assertNull(vault.unlock("1357"))
        assertTrue(File(vault.dir, ".nomedia").exists())
    }

    @Test fun add_encryptsRemovesOriginal_andRestoresExactBytes() {
        val key = vault.setUp("2468")
        val data = Random(1).nextBytes(3 * 1024 * 1024 + 17) // birden çok dilim
        val f = file("DCIM/tatil.jpg", data)
        val item = vault.add(key, f, now = 5)
        assertFalse(f.exists())
        assertEquals(data.size.toLong(), item.size)
        // Diskte açık metin yok.
        val dat = File(vault.dir, "${item.id}.dat").readBytes()
        assertFalse(dat.copyOfRange(1000, 1064).contentEquals(data.copyOfRange(1000, 1064)))

        val back = vault.restore(key, vault.list(key).single(), fallbackDir = tmp.root)
        assertEquals(f.path, back.path)
        assertArrayEquals(data, back.readBytes())
        assertTrue(vault.list(key).isEmpty())
        assertFalse(File(vault.dir, "${item.id}.dat").exists())
    }

    @Test fun list_needsSameKey_afterReopenWithPin() {
        vault.setUp("2468").let { vault.add(it, file("a/belge.pdf", byteArrayOf(9, 8, 7)), now = 1) }
        val again = vault.unlock("2468")!!
        val item = vault.list(again).single()
        assertEquals("belge.pdf", item.name)
        assertEquals(File(tmp.root, "a/belge.pdf").path, item.originalPath)
        assertFalse(item.hasThumbnail)
    }

    @Test fun thumbnail_isStoredEncrypted() {
        val key = vault.setUp("2468")
        val item = vault.add(key, file("x.jpg", byteArrayOf(5)))
        assertTrue(item.hasThumbnail)
        assertArrayEquals(byteArrayOf(1, 2, 3), vault.thumbnail(key, item))
    }

    @Test fun changePin_keepsFiles() {
        val key = vault.setUp("2468")
        vault.add(key, file("n.txt", "gizli".toByteArray()))
        vault.changePin(key, "yeni-parola")
        assertNull(vault.unlock("2468"))
        val k2 = vault.unlock("yeni-parola")!!
        val out = File(tmp.root, "out.txt")
        vault.decryptTo(k2, vault.list(k2).single(), out)
        assertEquals("gizli", out.readText())
    }

    @Test fun restore_whenNameTaken_addsNumber_andRecreatesFolder() {
        val key = vault.setUp("2468")
        vault.add(key, file("klasor/x.txt", "eski".toByteArray()))
        File(tmp.root, "klasor").deleteRecursively()
        val first = vault.restore(key, vault.list(key).single(), tmp.root)
        assertEquals("eski", first.readText())

        vault.add(key, first)
        file("klasor/x.txt", "yeni".toByteArray())
        val second = vault.restore(key, vault.list(key).single(), tmp.root)
        assertEquals("x (1).txt", second.name)
        assertEquals("eski", second.readText())
    }

    @Test fun cancelledAdd_keepsOriginal_andLeavesNoDebris() {
        val key = vault.setUp("2468")
        val f = file("v.mp4", ByteArray(600 * 1024))
        var calls = 0
        try {
            vault.add(key, f, cancelled = { ++calls > 1 })
        } catch (e: OperationCancelledException) {
        }
        assertTrue(f.exists())
        assertTrue(vault.list(key).isEmpty())
        assertEquals(setOf(Vault.HEADER, ".nomedia"), vault.dir.list()!!.toSet())
    }

    @Test fun tamperedContent_failsToDecrypt_andLeavesNoPartialFile() {
        val key = vault.setUp("2468")
        val item = vault.add(key, file("t.txt", ByteArray(5000) { it.toByte() }))
        val dat = File(vault.dir, "${item.id}.dat")
        val bytes = dat.readBytes().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() }
        dat.writeBytes(bytes)
        val out = File(tmp.root, "cikti.txt")
        val failed = runCatching { vault.decryptTo(key, item, out) }.isFailure
        assertTrue(failed)
        assertFalse(out.exists())
    }

    @Test fun unlock_upgradesOlderIterations_andKeepsFiles() {
        val dir = File(tmp.root, "eski")
        val old = Vault(dir, iterations = 500)
        val key = old.setUp("2468")
        val f = File(tmp.root, "not.txt").apply { writeText("gizli") }
        old.add(key, f)
        val upgraded = Vault(dir, iterations = 2000)
        val k2 = upgraded.unlock("2468")
        assertNotNull(k2)
        assertEquals(2000, upgraded.storedIterations())
        assertNull(upgraded.unlock("1357"))
        assertEquals(listOf("not.txt"), upgraded.list(upgraded.unlock("2468")!!).map { it.name })
    }
}
