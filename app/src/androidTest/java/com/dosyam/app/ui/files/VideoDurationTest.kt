package com.dosyam.app.ui.files

import android.media.MediaMetadataRetriever
import android.os.Environment
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Video süresi: MediaStore'daki videoda da, MediaStore dışındaki kopyada da aynı süre gelmeli. */
@RunWith(AndroidJUnit4::class)
class VideoDurationTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext

    @Test fun durationFromMediaStoreAndFromFile() {
        instr.uiAutomation.executeShellCommand("appops set ${ctx.packageName} MANAGE_EXTERNAL_STORAGE allow").close()
        Thread.sleep(500)
        val source = File(Environment.getExternalStorageDirectory(), "Movies/Dizi/Bölüm 2.mp4")
        assumeTrue(source.exists())
        val expected = MediaMetadataRetriever().use { r ->
            r.setDataSource(source.path)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong()
        }
        val copy = File(ctx.externalCacheDir, "sure_test.mp4")
        source.copyTo(copy, overwrite = true)

        val fromStore = VideoDurations.load(ctx, source)
        val fromFile = VideoDurations.load(ctx, copy)

        copy.delete()
        assertEquals(expected.toDouble(), fromStore!!.toDouble(), 1000.0)
        assertEquals(expected, fromFile)
    }

    @Test fun notAVideoGivesNull() {
        val junk = File(ctx.cacheDir, "bozuk.mp4").apply { writeText("video değil") }
        assertNull(VideoDurations.load(ctx, junk))
        junk.delete()
    }
}
