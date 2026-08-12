package com.example.callloggenerator.domain.generator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoOverlapGenerationTest {
    @Test fun oneHundredGeneratedCallsNeverOverlap() {
        val calls = BatchGenerationPlanner(SeededRandomSource(5))
            .plan(batchParams(count = 100, minInterval = 0, maxInterval = 60, minDuration = 1, maxDuration = 120))
            .calls().sortedBy { it.startTimestamp }
        assertEquals(100, calls.size)
        calls.zipWithNext().forEach { (previous, next) ->
            assertTrue(next.startTimestamp >= previous.startTimestamp + previous.durationSeconds * 1000)
        }
    }
}
