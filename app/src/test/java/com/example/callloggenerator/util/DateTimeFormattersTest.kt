package com.example.callloggenerator.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class DateTimeFormattersTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun relativeDateTime_formatsTodayYesterdayAndPreviousYear() {
        val now = epoch(2026, 8, 12, 16, 0)

        assertEquals("今天 14:36", formatRelativeDateTime(epoch(2026, 8, 12, 14, 36), now, zone))
        assertEquals("昨天 21:15", formatRelativeDateTime(epoch(2026, 8, 11, 21, 15), now, zone))
        assertEquals("8月10日 09:32", formatRelativeDateTime(epoch(2026, 8, 10, 9, 32), now, zone))
        assertEquals("2025年12月20日 13:00", formatRelativeDateTime(epoch(2025, 12, 20, 13, 0), now, zone))
    }

    @Test
    fun duration_formatsMinutesAndHours() {
        assertEquals("08:36", formatDuration(516))
        assertEquals("01:08:36", formatDuration(4_116))
        assertEquals("00:00", formatDuration(-1))
    }

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
}
