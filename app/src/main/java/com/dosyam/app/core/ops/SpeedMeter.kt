package com.dosyam.app.core.ops

import kotlin.math.ceil

/** Son [windowMs] içindeki örneklerden anlık hız ve kalan süre hesaplar. */
class SpeedMeter(private val windowMs: Long = 2000) {
    private val samples = ArrayDeque<Pair<Long, Long>>() // (zaman ms, bayt)

    fun record(bytesDone: Long, nowMs: Long) {
        samples.addLast(nowMs to bytesDone)
        while (samples.size > 2 && samples.first().first < nowMs - windowMs) samples.removeFirst()
    }

    fun bytesPerSecond(): Double {
        if (samples.size < 2) return 0.0
        val (t0, b0) = samples.first()
        val (t1, b1) = samples.last()
        val dt = t1 - t0
        return if (dt <= 0) 0.0 else (b1 - b0) * 1000.0 / dt
    }

    fun etaSeconds(remainingBytes: Long): Long? {
        val bps = bytesPerSecond()
        return if (bps <= 0) null else ceil(remainingBytes / bps).toLong()
    }

    fun reset() = samples.clear()
}
