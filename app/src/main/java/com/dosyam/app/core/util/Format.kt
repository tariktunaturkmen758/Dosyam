package com.dosyam.app.core.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TR = Locale.forLanguageTag("tr-TR")
private val UNITS = arrayOf("B", "KB", "MB", "GB", "TB", "PB")

fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < UNITS.size - 1) {
        value /= 1024
        unit++
    }
    return String.format(TR, "%.1f %s", value, UNITS[unit])
}

fun formatSpeed(bytesPerSecond: Double): String = formatSize(bytesPerSecond.toLong()) + "/s"

fun formatEta(seconds: Long): String = when {
    seconds < 60 -> "$seconds sn"
    seconds < 3600 -> String.format(TR, "%d dk %02d sn", seconds / 60, seconds % 60)
    else -> String.format(TR, "%d sa %02d dk", seconds / 3600, (seconds % 3600) / 60)
}

private val DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", TR)

fun formatDate(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    DATE_FORMAT.format(Instant.ofEpochMilli(epochMs).atZone(zone))
