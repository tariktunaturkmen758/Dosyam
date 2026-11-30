package com.dosyam.app.core.ops

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random

class ZipOpsTest {
    @get:org.junit.Rule val turkish = com.dosyam.app.TurkishStrings()

    @get:Rule val tmp = TemporaryFolder()

    private val never = { false }
    private fun file(path: String, bytes: ByteArray) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeBytes(bytes) }

    private fun rawZip(name: String, charset: Charset, vararg entries: Pair<String, String>): File {
        val z = File(tmp.root, name)
        ZipOutputStream(z.outputStream(), charset).use { out ->
            for ((n, text) in entries) {
                out.putNextEntry(ZipEntry(n)); out.write(text.toByteArray()); out.closeEntry()
            }
        }
        return z
    }

    @Test fun zipThenUnzip_roundTrip() {
        val data = Random.nextBytes(100_000)
        file("k/klasör/iç.bin", data)
        file("k/tek.txt", "merhaba".toByteArray())
        File(tmp.root, "k/klasör/bos").mkdirs()
        val zip = File(tmp.root, "arsiv.zip")
        ZipOps.zip(listOf(File(tmp.root, "k/klasör"), File(tmp.root, "k/tek.txt")), zip, {}, never)
        assertTrue(ZipOps.uncompressedSize(zip) >= 100_007)

        val out = ZipOps.unzip(zip, File(tmp.root, "cikti").apply { mkdirs() }, {}, never)
        assertEquals("arsiv", out.name)
        assertArrayEquals(data, File(out, "klasör/iç.bin").readBytes())
        assertEquals("merhaba", File(out, "tek.txt").readText())
        assertTrue(File(out, "klasör/bos").isDirectory)
    }

    @Test fun unzip_targetFolderTaken_addsNumber() {
        val zip = rawZip("a.zip", Charsets.UTF_8, "x.txt" to "1")
        val dest = tmp.newFolder("d")
        File(dest, "a").mkdirs()
        assertEquals("a (1)", ZipOps.unzip(zip, dest, {}, never).name)
    }

    @Test fun legacyTurkishCodepage_namesDecoded() {
        val zip = rawZip("eski.zip", Charset.forName("IBM857"), "şöğü.txt" to "tr")
        val out = ZipOps.unzip(zip, tmp.newFolder("d"), {}, never)
        assertEquals("tr", File(out, "şöğü.txt").readText())
    }

    @Test fun zipSlip_entryOutsideIsNotWritten() {
        val zip = rawZip("kotu.zip", Charsets.UTF_8, "../kacak.txt" to "x", "iyi.txt" to "y")
        val dest = tmp.newFolder("d")
        val out = ZipOps.unzip(zip, dest, {}, never)
        assertFalse(File(dest, "kacak.txt").exists())
        assertFalse(File(tmp.root, "kacak.txt").exists())
        assertEquals("y", File(out, "iyi.txt").readText())
    }

    @Test fun unzip_cancel_removesCreatedFolder() {
        val zip = rawZip("b.zip", Charsets.UTF_8, "1.txt" to "a", "2.txt" to "b")
        val dest = tmp.newFolder("d")
        try {
            ZipOps.unzip(zip, dest, {}, { true })
            fail("iptal bekleniyordu")
        } catch (e: OperationCancelledException) {
            assertEquals(0, dest.list()!!.size)
        }
    }

    @Test fun zip_cancel_removesPartialZip() {
        file("k/a.bin", Random.nextBytes(1000))
        val zip = File(tmp.root, "yarim.zip")
        try {
            ZipOps.zip(listOf(File(tmp.root, "k")), zip, {}, { true })
            fail("iptal bekleniyordu")
        } catch (e: OperationCancelledException) {
            assertFalse(zip.exists())
        }
    }
}
