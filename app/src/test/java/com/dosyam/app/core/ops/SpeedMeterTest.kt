package com.dosyam.app.core.ops

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedMeterTest {
    private val mb = 1L shl 20

    @Test fun noDataMeansZeroAndNoEta() {
        val m = SpeedMeter()
        assertEquals(0.0, m.bytesPerSecond(), 0.0)
        assertNull(m.etaSeconds(10 * mb))
    }

    @Test fun computesRateOverWindow() {
        val m = SpeedMeter()
        m.record(0, 0)
        m.record(100 * mb, 1000)
        assertEquals(100.0 * mb, m.bytesPerSecond(), 1.0)
        assertEquals(2L, m.etaSeconds(200 * mb))
    }

    @Test fun oldSamplesLeaveTheWindow() {
        val m = SpeedMeter(windowMs = 2000)
        m.record(0, 0)
        m.record(10 * mb, 1000)      // yavaş başlangıç
        m.record(310 * mb, 4000)     // son 2 sn: 300 MB / 3 sn değil, pencere içi örneklere göre
        m.record(510 * mb, 5000)
        assertEquals(200.0 * mb, m.bytesPerSecond(), 1.0)
    }
}
