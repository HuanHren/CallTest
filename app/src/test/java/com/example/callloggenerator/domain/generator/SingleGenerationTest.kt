package com.example.callloggenerator.domain.generator

import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SingleGenerationTest {
    private val now = 1_725_000_000_000L
    private val engine = CallGenerationEngine(nowProvider = { now })

    @Test
    fun validCallPreservesDateMillisecondsAndDurationSeconds() {
        val result = engine.prepareSingle(params()) as SingleGenerationResult.Ready

        assertEquals(1_724_999_000_123L, result.call.startTimestamp)
        assertEquals(516L, result.call.durationSeconds)
        assertFalse(result.isFuture)
    }

    @Test
    fun missedCallUsesZeroDuration() {
        val result = engine.prepareSingle(params(type = CallType.MISSED))
            as SingleGenerationResult.Ready

        assertEquals(0L, result.call.durationSeconds)
    }

    @Test
    fun rejectedCallUsesZeroDuration() {
        val result = engine.prepareSingle(params(type = CallType.REJECTED))
            as SingleGenerationResult.Ready

        assertEquals(0L, result.call.durationSeconds)
    }

    @Test
    fun futureTimestampRequiresExplicitConfirmationSignal() {
        val result = engine.prepareSingle(params(timestamp = now + 1))
            as SingleGenerationResult.Ready

        assertTrue(result.isFuture)
    }

    @Test
    fun androidSupportedNumberCharactersAreNotRestrictedToMobileRegex() {
        val result = engine.prepareSingle(params(number = "+86 (010) 1234-5678"))

        assertTrue(result is SingleGenerationResult.Ready)
    }

    @Test
    fun blankNumberIsRejected() {
        val result = engine.prepareSingle(params(number = "  "))

        assertTrue(result is SingleGenerationResult.Invalid)
    }

    private fun params(
        number: String = "13800138000",
        timestamp: Long = 1_724_999_000_123L,
        type: CallType = CallType.OUTGOING
    ) = SingleGenerationParams(
        phoneNumber = number,
        startTimestamp = timestamp,
        durationSeconds = 516,
        callType = type,
        simSlot = SimSlot.SIM_1
    )
}
