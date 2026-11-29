package com.dosyam.app.core.storage

import android.media.MediaScannerConnection
import android.os.Environment
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dosyam.app.core.model.Category
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class MediaIndexTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val context = instr.targetContext
    private val file = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "dosyam_test.mp4")

    @Before fun setUp() {
        instr.uiAutomation.executeShellCommand("appops set ${context.packageName} MANAGE_EXTERNAL_STORAGE allow").close()
        Thread.sleep(500)
        file.writeBytes(ByteArray(16))
        scan(file)
    }

    @After fun tearDown() {
        file.delete()
        scan(file)
    }

    private fun scan(f: File) {
        val latch = CountDownLatch(1)
        MediaScannerConnection.scanFile(context, arrayOf(f.path), null) { _, _ -> latch.countDown() }
        latch.await(10, TimeUnit.SECONDS)
    }

    @Test fun findsNewFileInCategorySearchAndRecent() = runBlocking {
        val index = MediaIndex(context)
        assertTrue(index.list(Category.VIDEOS).any { it.file == file })
        assertTrue(index.search("DOSYAM_test", null).any { it.file == file })
        assertTrue(index.recent().any { it.file == file })
        assertTrue((index.counts()[Category.VIDEOS] ?: 0) >= 1)
    }

    @Test fun primaryVolumeHasSensibleSizes() {
        val v = storageVolumes(context).first()
        assertTrue(v.isPrimary)
        assertTrue(v.totalBytes > v.freeBytes && v.freeBytes > 0)
    }
}
