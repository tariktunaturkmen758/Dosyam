package com.dosyam.app.core.util

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val UNITS = arrayOf("B", "KB", "MB", "GB", "TB", "PB")

fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < UNITS.size - 1) {
        value /= 1024
        unit++
    }
    return String.format(Locale.getDefault(), "%.1f %s", value, UNITS[unit])
}

fun formatSpeed(bytesPerSecond: Double): String = formatSize(bytesPerSecond.toLong()) + "/s"

fun formatEta(seconds: Long): String = when {
    seconds < 60 -> str(R.string.time_sec, seconds)
    seconds < 3600 -> str(R.string.time_min_sec, seconds / 60, seconds % 60)
    else -> str(R.string.time_hour_min, seconds / 3600, (seconds % 3600) / 60)
}

/** Kısa tarih ve saat, dilin alışılmış biçiminde (tr: 30.11.2026 14:05, en: 11/30/26, 2:05 PM). */
fun formatDate(epochMs: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(locale).format(Instant.ofEpochMilli(epochMs).atZone(zone))
