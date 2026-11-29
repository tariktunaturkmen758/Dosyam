package com.dosyam.app.ui.files

import android.media.MediaMetadataRetriever
import android.os.Environment
import android.util.Log
import android.util.Size
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Teşhis: video küçük resmi için kare çıkarma ile sistemin hazır küçük resmi arasındaki süre farkı. */
@RunWith(AndroidJUnit4::class)
class VideoThumbnailTimingTest {
    @Test fun compareFrameExtractionWithSystemThumbnail() {
        val instr = InstrumentationRegistry.getInstrumentation()
        val ctx = instr.targetContext
        instr.uiAutomation.executeShellCommand("appops set ${ctx.packageName} MANAGE_EXTERNAL_STORAGE allow").close()
        Thread.sleep(500)
        val file = File(Environment.getExternalStorageDirectory(), "Movies/Dizi/Bölüm 1.mp4")
        assumeTrue(file.exists())

        val t0 = System.nanoTime()
        MediaMetadataRetriever().use { r ->
            r.setDataSource(file.path)
            assertNotNull(r.getFrameAtTime(0))
        }
        val frameMs = (System.nanoTime() - t0) / 1_000_000

        val t1 = System.nanoTime()
        assertNotNull(systemVideoThumbnail(ctx, file, Size(320, 320)))
        val systemMs = (System.nanoTime() - t1) / 1_000_000
        // İkinci çağrı: sistem önbelleği
        val t2 = System.nanoTime()
        systemVideoThumbnail(ctx, file, Size(320, 320))
        val systemCachedMs = (System.nanoTime() - t2) / 1_000_000
        Log.i("Dosyam", "küçük resim: kare çıkarma $frameMs ms, sistem $systemMs ms, sistem (2.) $systemCachedMs ms")
    }
}
