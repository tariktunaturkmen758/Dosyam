package com.dosyam.app.core.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset

class FormatTest {
    @Test fun zero() = assertEquals("0 B", formatSize(0))
    @Test fun bytes() = assertEquals("999 B", formatSize(999))
    @Test fun kilobytes() = assertEquals("1,5 KB", formatSize(1536))
    @Test fun gigabytes() = assertEquals("8,9 GB", formatSize(9_556_302_233))
    @Test fun terabyte() = assertEquals("1,0 TB", formatSize(1L shl 40))
    @Test fun speed() = assertEquals("245,1 MB/s", formatSpeed(257_000_000.0))
    @Test fun etaSeconds() = assertEquals("12 sn", formatEta(12))
    @Test fun etaMinutes() = assertEquals("1 dk 05 sn", formatEta(65))
    @Test fun etaHours() = assertEquals("1 sa 02 dk", formatEta(3725))
    @Test fun date() = assertEquals("01.01.1970 00:00", formatDate(0, ZoneOffset.UTC))
}
