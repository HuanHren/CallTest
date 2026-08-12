package com.example.callloggenerator.domain.generator

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeSlotGenerationTest {
    private val zone = ZoneId.systemDefault()

    @Test fun randomCallsStartAndEndInsideSlots() {
        val slots = listOf(
            TimeSlot(LocalTime.of(9, 0), LocalTime.of(12, 0)),
            TimeSlot(LocalTime.of(13, 30), LocalTime.of(18, 0))
        )
        val calls = BatchGenerationPlanner(SeededRandomSource(6)).plan(
            batchParams(count = 100, mode = TimeGenerationMode.RANDOM_WITHIN_SLOTS, slots = slots, minDuration = 1, maxDuration = 300)
        ).calls()
        calls.forEach { call ->
            val start = Instant.ofEpochMilli(call.startTimestamp).atZone(zone).toLocalDateTime()
            val end = start.plusSeconds(call.durationSeconds)
            assertTrue(slots.any { !start.toLocalTime().isBefore(it.start) && !end.toLocalTime().isAfter(it.end) })
        }
    }

    @Test fun intervalModeJumpsAcrossSlotGap() {
        val slots = listOf(
            TimeSlot(LocalTime.of(9, 0), LocalTime.of(12, 0)),
            TimeSlot(LocalTime.of(13, 30), LocalTime.of(18, 0))
        )
        val date = LocalDate.of(2026, 8, 1)
        val calls = BatchGenerationPlanner(SeededRandomSource(7)).plan(
            batchParams(
                count = 2,
                startDate = date,
                intervalStart = date.atTime(11, 59, 50),
                slots = slots,
                minDuration = 10,
                maxDuration = 10,
                minInterval = 300,
                maxInterval = 300
            )
        ).calls()
        val second = Instant.ofEpochMilli(calls[1].startTimestamp).atZone(zone).toLocalTime()
        assertEquals(LocalTime.of(13, 30), second)
    }

    @Test fun intervalModeMovesToNextValidDate() {
        val start = LocalDate.of(2026, 8, 1)
        val calls = BatchGenerationPlanner(SeededRandomSource(8)).plan(
            batchParams(
                count = 2,
                startDate = start,
                endDate = start.plusDays(1),
                intervalStart = start.atTime(17, 59, 59),
                slots = listOf(TimeSlot(LocalTime.of(9, 0), LocalTime.of(18, 0))),
                minDuration = 1,
                maxDuration = 1,
                minInterval = 1,
                maxInterval = 1
            )
        ).calls()
        val second = Instant.ofEpochMilli(calls[1].startTimestamp).atZone(zone).toLocalDateTime()
        assertEquals(start.plusDays(1), second.toLocalDate())
        assertEquals(LocalTime.of(9, 0), second.toLocalTime())
    }
}
