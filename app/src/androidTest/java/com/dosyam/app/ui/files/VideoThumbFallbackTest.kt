package com.dosyam.app.ui.files

import android.os.Environment
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.SingletonImageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** MediaStore'da olmayan (ör. .nomedia klasöründeki) videoda küçük resim kare çıkarılarak gelmeli. */
@RunWith(AndroidJUnit4::class)
class VideoThumbFallbackTest {
    @Test fun videoOutsideMediaStoreGetsThumbnail() = runBlocking {
        val instr = InstrumentationRegistry.getInstrumentation()
        val ctx = instr.targetContext
        instr.uiAutomation.executeShellCommand("appops set ${ctx.packageName} MANAGE_EXTERNAL_STORAGE allow").close()
        Thread.sleep(500)
        val source = File(Environment.getExternalStorageDirectory(), "Movies/Dizi/Bölüm 2.mp4")
        assumeTrue(source.exists())
        // Uygulamanın kendi klasörü MediaStore'a girmez: yalnız yedek yol çalışabilir.
        val video = File(ctx.externalCacheDir, "yedek_test.mp4")
        source.copyTo(video, overwrite = true)

        val result = SingletonImageLoader.get(ctx).execute(
            ImageRequest.Builder(ctx).data(VideoThumb(video)).build()
        )

        video.delete()
        assertTrue("küçük resim gelmedi: ${(result as? ErrorResult)?.throwable}", result is SuccessResult)
    }
}
