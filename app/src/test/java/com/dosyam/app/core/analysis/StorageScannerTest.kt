package com.dosyam.app.core.analysis

import com.dosyam.app.core.model.FileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StorageScannerTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun file(path: String, bytes: ByteArray, modified: Long = 1_000_000L): File =
        File(tmp.root, path).also { it.parentFile!!.mkdirs(); it.writeBytes(bytes); it.setLastModified(modified) }

    private fun dir(path: String): File = File(tmp.root, path).also { it.mkdirs() }

    private fun scanner() = StorageScanner(largeThreshold = 1000, duplicateMinSize = 10)

    @Test fun sumsBytesAndCountsByKind() {
        file("DCIM/a.jpg", ByteArray(100))
        file("DCIM/b.png", ByteArray(50))
        file("Movies/c.mp4", ByteArray(300))
        file("x.bin", ByteArray(7))
        val r = scanner().scan(listOf(tmp.root))
        assertEquals(150L, r.bytesByKind[FileKind.IMAGE])
        assertEquals(2, r.countByKind[FileKind.IMAGE])
        assertEquals(300L, r.bytesByKind[FileKind.VIDEO])
        assertEquals(7L, r.bytesByKind[FileKind.OTHER])
        assertEquals(457L, r.totalBytes)
        assertEquals(4, r.fileCount)
    }

    @Test fun largeFilesAboveThresholdSortedDescending() {
        file("a.mp4", ByteArray(1500))
        file("b.zip", ByteArray(3000))
        file("c.txt", ByteArray(999))
        val r = scanner().scan(listOf(tmp.root))
        assertEquals(listOf("b.zip", "a.mp4"), r.largeFiles.map { it.file.name })
    }

    @Test fun emptyDirsReportOnlyTopmostAndSkipProtected() {
        dir("Bos/Ic/DahaIc")          // tamamen boş ağaç → yalnız "Bos"
        dir("Dolu/BosAlt")            // "Dolu" bir dosya içeriyor → "Dolu/BosAlt"
        file("Dolu/not.txt", ByteArray(3))
        dir("DCIM")                   // kökteki standart klasör → raporlanmaz
        dir(".gizli")                 // gizli → raporlanmaz
        dir("Kutu/.thumbnails")       // gizli boş klasör içerik sayılır → "Kutu" raporlanmaz
        val r = scanner().scan(listOf(tmp.root))
        val names = r.emptyDirs.map { it.relativeTo(tmp.root).invariantSeparatorsPath }.toSet()
        assertEquals(setOf("Bos", "Dolu/BosAlt"), names)
    }

    @Test fun trashFolderIsSkipped() {
        file(".Dosyam_Cop/eski.mp4", ByteArray(5000))
        file("a.txt", ByteArray(5))
        val r = scanner().scan(listOf(tmp.root))
        assertEquals(5L, r.totalBytes)
        assertTrue(r.largeFiles.isEmpty())
    }

    @Test fun apksAreListed() {
        file("Download/oyun.apk", ByteArray(20))
        val r = scanner().scan(listOf(tmp.root))
        assertEquals(listOf("oyun.apk"), r.apks.map { it.file.name })
    }

    @Test fun duplicatesNeedIdenticalContent() {
        val same = ByteArray(200) { (it % 7).toByte() }
        file("A/foto.jpg", same, modified = 2_000_000L)
        file("B/foto (1).jpg", same, modified = 1_000_000L)
        file("C/baska.jpg", ByteArray(200) { 9 })                          // aynı boyut, farklı içerik
        val middle = same.copyOf().also { it[100] = 42 }
        file("D/ortasi-farkli.jpg", middle)                                 // baş/son aynı, ortası farklı
        file("kucuk1.txt", ByteArray(5)); file("kucuk2.txt", ByteArray(5)) // eşik altı
        val r = scanner().scan(listOf(tmp.root))
        val groups = DuplicateFinder(sampleSize = 16).find(r.sameSizeGroups)
        assertEquals(1, groups.size)
        assertEquals(setOf("foto.jpg", "foto (1).jpg"), groups[0].files.map { it.file.name }.toSet())
        assertEquals(200L, groups[0].wastedBytes)
        // En eski olan saklanır.
        assertEquals("foto (1).jpg", groups[0].suggestedKeep.file.name)
    }

    @Test fun multipleRootsAreMerged() {
        file("ic/a.jpg", ByteArray(40))
        file("sd/b.jpg", ByteArray(60))
        val r = scanner().scan(listOf(File(tmp.root, "ic"), File(tmp.root, "sd")))
        assertEquals(100L, r.bytesByKind[FileKind.IMAGE])
    }
}
