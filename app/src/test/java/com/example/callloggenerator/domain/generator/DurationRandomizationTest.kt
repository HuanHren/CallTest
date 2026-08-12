package com.example.callloggenerator.domain.generator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DurationRandomizationTest {
    @Test fun equalBoundsAlwaysReturnThatDuration() {
        val calls = BatchGenerationPlanner(SeededRandomSource(1))
            .plan(batchParams(count = 30, minDuration = 17, maxDuration = 17)).calls()
        assertTrue(calls.all { it.durationSeconds == 17L })
    }

    @Test fun everyDurationIsWithinInclusiveBounds() {
        val calls = BatchGenerationPlanner(SeededRandomSource(2))
            .plan(batchParams(count = 100, minDuration = 10, maxDuration = 30)).calls()
        assertEquals(100, calls.size)
        assertTrue(calls.all { it.durationSeconds in 10L..30L })
    }
}
