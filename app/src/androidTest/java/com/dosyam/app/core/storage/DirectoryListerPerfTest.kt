package com.dosyam.app.core.storage

import android.os.Environment
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dosyam.app.core.util.SortOrder
import com.dosyam.app.core.util.sortedFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Spec §9 Faz 1 madde 6: 5.000 dosyalı klasör 1 sn içinde listelenip sıralanmalı.
 * Gerçek cihaz ölçütüdür; yalnızca `-e perf true` verildiğinde ve /sdcard/perf hazırsa koşar
 * (emülatörün FUSE katmanı çok yavaş: kabukta `ls -l` bile 17 sn sürüyor).
 */
@RunWith(AndroidJUnit4::class)
class DirectoryListerPerfTest {
    @Test fun fiveThousandFiles_listAndSortUnderOneSecond() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("performans testi: -e perf true ile çalıştırın", args.getString("perf") == "true")
        val instr = InstrumentationRegistry.getInstrumentation()
        instr.uiAutomation.executeShellCommand("appops set ${instr.targetContext.packageName} MANAGE_EXTERNAL_STORAGE allow").close()
        Thread.sleep(500)
        val dir = File(Environment.getExternalStorageDirectory(), "perf")
        assumeTrue("önce /sdcard/perf içinde 5000 dosya oluşturun", (dir.list()?.size ?: 0) >= 5000)
        listDirectory(dir, false) // ısınma
        val t0 = System.nanoTime()
        val items = listDirectory(dir, false)!!.sortedFor(SortOrder())
        val ms = (System.nanoTime() - t0) / 1_000_000
        Log.i("Dosyam", "5000 dosya listele+sırala: $ms ms")
        assertEquals(5000, items.size)
        assertEquals("dosya_1.txt", items[0].name)
        assertEquals("dosya_2.txt", items[1].name)
        assertTrue("$ms ms > 1000 ms", ms < 1000)
    }
}
