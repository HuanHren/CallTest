package com.example.callloggenerator.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val chinaLocale = Locale.SIMPLIFIED_CHINESE
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", chinaLocale)
private val currentYearFormatter = DateTimeFormatter.ofPattern("M月d日 HH:mm", chinaLocale)
private val fullDateFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", chinaLocale)

fun formatRelativeDateTime(
    timestamp: Long,
    now: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault()
): String {
    val dateTime = Instant.ofEpochMilli(timestamp).atZone(zoneId)
    val today = Instant.ofEpochMilli(now).atZone(zoneId).toLocalDate()
    return when (dateTime.toLocalDate()) {
        today -> "今天 ${dateTime.format(timeFormatter)}"
        today.minusDays(1) -> "昨天 ${dateTime.format(timeFormatter)}"
        else -> if (dateTime.year == today.year) {
            dateTime.format(currentYearFormatter)
        } else {
            dateTime.format(fullDateFormatter)
        }
    }
}

fun formatDuration(totalSeconds: Long): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    val hours = safeSeconds / 3600
    val minutes = (safeSeconds % 3600) / 60
    val seconds = safeSeconds % 60
    return if (hours > 0) {
        "%02d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

fun formatEditorDate(timestamp: Long): String =
    Instant.ofEpochMilli(timestamp)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(chinaLocale))

fun formatEditorTime(timestamp: Long): String =
    Instant.ofEpochMilli(timestamp)
        .atZone(ZoneId.systemDefault())
        .toLocalTime()
        .format(timeFormatter)

fun formatFullDateTime(timestamp: Long): String =
    Instant.ofEpochMilli(timestamp)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm:ss", chinaLocale))

fun updateDate(timestamp: Long, date: LocalDate): Long {
    val zone = ZoneId.systemDefault()
    val time = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalTime()
    return date.atTime(time).atZone(zone).toInstant().toEpochMilli()
}
