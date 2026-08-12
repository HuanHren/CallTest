package com.example.callloggenerator.domain.generator

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DateRuleTest {
    @Test fun everyDayIncludesWeekend() {
        val saturday = LocalDate.of(2026, 8, 8)
        val calls = BatchGenerationPlanner(SeededRandomSource(20)).plan(
            batchParams(count = 1, startDate = saturday, endDate = saturday)
        ).calls()
        assertEquals(1, calls.size)
    }

    @Test fun weekdayFallbackDoesNotPretendWeekendIsLegalWorkday() {
        val saturday = LocalDate.of(2026, 8, 8)
        assertFalse(WeekdayFallbackWorkdayProvider.isWorkday(saturday))
        assertTrue(WeekdayFallbackWorkdayProvider.strategyLabel.contains("不含中国法定调休"))
    }

    @Test fun overlappingSlotsAreRejected() {
        val result = BatchGenerationPlanner(SeededRandomSource(21)).plan(
            batchParams(
                slots = listOf(
                    TimeSlot(LocalTime.of(9, 0), LocalTime.of(12, 0)),
                    TimeSlot(LocalTime.of(11, 30), LocalTime.of(14, 0))
                )
            )
        )
        assertTrue(result is GenerationPlanResult.InvalidParams)
    }
}
