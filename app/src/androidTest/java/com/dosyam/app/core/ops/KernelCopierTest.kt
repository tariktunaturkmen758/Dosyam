package com.dosyam.app.core.ops

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class KernelCopierTest {
    private val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "kopya-testi").apply { mkdirs() }

    @After fun cleanup() { dir.deleteRecursively() }

    private fun bigFile(mb: Int): File {
        val f = File(dir, "kaynak.bin")
        val block = Random.nextBytes(1 shl 20)
        FileOutputStream(f).use { out -> repeat(mb) { out.write(block) } }
        return f
    }

    private fun sha(f: File): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(1 shl 20)
            while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest()
    }

    private fun measure(name: String, copier: ByteCopier, src: File): File {
        val dst = File(dir, "$name.bin")
        var last = 0L
        val t0 = System.nanoTime()
        copier.copy(src, dst, { last = it }, { false }, false)
        val sec = (System.nanoTime() - t0) / 1e9
        Log.i("Dosyam", "$name: ${src.length() / (1 shl 20)} MB, %.2f sn, %.1f MB/s".format(sec, src.length() / sec / (1 shl 20)))
        assertTrue("son ilerleme toplam boyuta ulaşmalı", last == src.length())
        return dst
    }

    @Test fun kernelCopy_isByteIdentical_andLogsSpeed() {
        val src = bigFile(64)
        val expected = sha(src)
        // Sırayı değiştirerek iki tur: önbellek etkisi tek tarafa yazılmasın.
        repeat(2) { round ->
            val order = if (round % 2 == 0) listOf("ChannelCopier" to ChannelCopier(), "KernelCopier" to KernelCopier())
            else listOf("KernelCopier" to KernelCopier(), "ChannelCopier" to ChannelCopier())
            for ((name, copier) in order) {
                val out = measure(name, copier, src)
                assertArrayEquals(expected, sha(out))
                out.delete()
            }
        }
    }

    @Test fun kernelCopy_cancels() {
        val src = bigFile(64)
        try {
            KernelCopier().copy(src, File(dir, "iptal.bin"), {}, { true }, false)
            fail("iptal istisnası bekleniyordu")
        } catch (e: OperationCancelledException) {
            // beklenen
        }
    }
}
