package com.dosyam.app.core.util

import com.dosyam.app.TurkishStrings
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset

class FormatTest {
    @get:org.junit.Rule val turkish = com.dosyam.app.TurkishStrings()

    @Test fun zero() = assertEquals("0 B", formatSize(0))
    @Test fun bytes() = assertEquals("999 B", formatSize(999))
    @Test fun kilobytes() = assertEquals("1,5 KB", formatSize(1536))
    @Test fun gigabytes() = assertEquals("8,9 GB", formatSize(9_556_302_233))
    @Test fun terabyte() = assertEquals("1,0 TB", formatSize(1L shl 40))
    @Test fun speed() = assertEquals("245,1 MB/s", formatSpeed(257_000_000.0))
    @Test fun etaSeconds() = assertEquals("12 sn", formatEta(12))
    @Test fun etaMinutes() = assertEquals("1 dk 05 sn", formatEta(65))
    @Test fun etaHours() = assertEquals("1 sa 02 dk", formatEta(3725))
    // Tarih, dilin alışılmış kısa biçiminde: tarih ve 24 saatlik saat Türkçede, AM/PM İngilizcede.
    @Test fun dateTurkish() = formatDate(0, ZoneOffset.UTC, TurkishStrings.TR).let { assert("1970" in it && "00:00" in it) { it } }
    @Test fun dateEnglish() = formatDate(0, ZoneOffset.UTC, java.util.Locale.US).let { assert("70" in it && "AM" in it) { it } }
}
