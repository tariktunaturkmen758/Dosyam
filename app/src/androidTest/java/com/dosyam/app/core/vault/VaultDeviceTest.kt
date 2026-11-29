package com.dosyam.app.core.vault

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.random.Random

/** Android'in kendi şifreleme sağlayıcısında (Conscrypt) kasa: gerçek tur sayısıyla, büyük dosya. */
@RunWith(AndroidJUnit4::class)
class VaultDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = File(context.cacheDir, "kasatest").apply { deleteRecursively(); mkdirs() }

    @After fun tearDown() { root.deleteRecursively() }

    @Test fun realIterations_bigFile_roundTrip() {
        val vault = Vault(File(root, Vault.DIR_NAME))
        val t0 = System.nanoTime()
        val key = vault.setUp("parola-123")
        val setupMs = (System.nanoTime() - t0) / 1_000_000
        android.util.Log.i("VaultDeviceTest", "PIN türetme: $setupMs ms")
        val data = Random(7).nextBytes(20 * 1024 * 1024)
        val f = File(root, "video.mp4").apply { writeBytes(data) }
        vault.add(key, f)
        assertFalse(f.exists())
        assertNull(vault.unlock("yanlis"))
        val again = vault.unlock("parola-123")
        assertNotNull(again)
        assertTrue(vault.accepts(again!!))
        val back = vault.restore(again, vault.list(again).single(), root)
        assertArrayEquals(data, back.readBytes())
    }
}
