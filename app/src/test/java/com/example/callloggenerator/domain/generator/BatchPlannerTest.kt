package com.example.callloggenerator.domain.generator

import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchPlannerTest {
    @Test fun impossibleCapacityReturnsWithoutHanging() {
        val result = BatchGenerationPlanner(SeededRandomSource(9)).plan(
            batchParams(
                count = 100,
                mode = TimeGenerationMode.RANDOM_WITHIN_SLOTS,
                slots = listOf(TimeSlot(LocalTime.of(9, 0), LocalTime.of(9, 1))),
                minDuration = 300,
                maxDuration = 300
            )
        )
        assertTrue(result is GenerationPlanResult.InsufficientTimeCapacity)
    }

    @Test fun uniqueInRangeRejectsMoreCallsThanNumbers() {
        val result = BatchGenerationPlanner(SeededRandomSource(10)).plan(
            batchParams(count = 4, numbers = listOf("A", "B", "C"), application = SlotApplicationMode.UNIQUE_IN_RANGE)
        )
        assertTrue(result is GenerationPlanResult.InsufficientNumberCapacity)
    }

    @Test fun uniqueInRangeUsesEveryNumberOnlyOnce() {
        val calls = BatchGenerationPlanner(SeededRandomSource(11)).plan(
            batchParams(count = 3, numbers = listOf("A", "B", "C"), application = SlotApplicationMode.UNIQUE_IN_RANGE)
        ).calls()
        assertEquals(3, calls.map { it.phoneNumber }.distinct().size)
    }

    @Test fun repeatDailyAllowsNumbersOnDifferentDates() {
        val start = LocalDate.of(2026, 8, 1)
        val calls = BatchGenerationPlanner(SeededRandomSource(12)).plan(
            batchParams(
                count = 4,
                numbers = listOf("A", "B"),
                startDate = start,
                endDate = start.plusDays(1),
                slots = listOf(TimeSlot(LocalTime.of(9, 0), LocalTime.of(9, 0, 2))),
                minDuration = 1,
                maxDuration = 1,
                minInterval = 0,
                maxInterval = 0
            )
        ).calls()
        assertEquals(listOf("A", "B", "A", "B"), calls.map { it.phoneNumber })
    }

    @Test fun weightedTypesIncludeAllTypesAndMissedRejectedHaveZeroDuration() {
        val calls = BatchGenerationPlanner(SeededRandomSource(150)).plan(
            batchParams(
                count = 100,
                minDuration = 10,
                maxDuration = 10,
                minInterval = 0,
                maxInterval = 0,
                typeStrategy = CallTypeStrategy.Weighted(CallType.entries.associateWith { 1 })
            )
        ).calls()
        assertEquals(CallType.entries.toSet(), calls.map { it.callType }.toSet())
        assertTrue(calls.filter { it.callType == CallType.MISSED || it.callType == CallType.REJECTED }.all { it.durationSeconds == 0L })
    }

    @Test fun fixedAndRandomSimUseOnlyAvailableSlots() {
        val fixed = BatchGenerationPlanner(SeededRandomSource(13)).plan(
            batchParams(count = 3, simStrategy = SimStrategy.Fixed(SimSlot.SIM_2))
        ).calls()
        assertTrue(fixed.all { it.simSlot == SimSlot.SIM_2 })
        val random = BatchGenerationPlanner(CyclingRandomSource()).plan(
            batchParams(count = 20, simStrategy = SimStrategy.RandomAvailable)
        ).calls()
        assertEquals(setOf(SimSlot.SIM_1, SimSlot.SIM_2), random.map { it.simSlot }.toSet())
    }

    @Test fun legalWorkdayUsesExplicitWeekdayFallback() {
        val friday = LocalDate.of(2026, 8, 7)
        val calls = BatchGenerationPlanner(SeededRandomSource(14)).plan(
            batchParams(
                count = 2,
                startDate = friday,
                endDate = friday.plusDays(3),
                dateRule = DateRule.LEGAL_WORKDAY,
                slots = listOf(TimeSlot(LocalTime.of(9, 0), LocalTime.of(9, 0, 1))),
                minDuration = 1,
                maxDuration = 1,
                minInterval = 0,
                maxInterval = 0
            )
        ).calls()
        assertEquals(2, calls.size)
    }
}
