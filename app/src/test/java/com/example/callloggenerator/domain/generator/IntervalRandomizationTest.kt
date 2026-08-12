package com.example.callloggenerator.domain.generator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntervalRandomizationTest {
    @Test fun nextStartEqualsPreviousEndPlusInterval() {
        val calls = BatchGenerationPlanner(SeededRandomSource(3))
            .plan(batchParams(count = 20, minInterval = 7, maxInterval = 7, minDuration = 11, maxDuration = 11))
            .calls()
        calls.zipWithNext().forEach { (previous, next) ->
            assertEquals(previous.startTimestamp + 18_000L, next.startTimestamp)
        }
    }

    @Test fun randomizedIntervalsStayWithinBounds() {
        val calls = BatchGenerationPlanner(SeededRandomSource(4))
            .plan(batchParams(count = 50, minInterval = 3, maxInterval = 9, minDuration = 10, maxDuration = 10))
            .calls()
        calls.zipWithNext().forEach { (previous, next) ->
            val gap = (next.startTimestamp - previous.startTimestamp) / 1000 - previous.durationSeconds
            assertTrue(gap in 3L..9L)
        }
    }
}
