package com.example.callloggenerator.data.systemcalllog

import android.provider.CallLog
import com.example.callloggenerator.domain.generator.GeneratedCall
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import com.example.callloggenerator.domain.systemcalllog.PhoneAccountCandidate
import com.example.callloggenerator.domain.systemcalllog.PhoneAccountMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SystemCallLogMapperTest {
    private val mapper = SystemCallLogMapper()

    @Test
    fun incoming_mapsToAndroidIncomingType() {
        assertEquals(CallLog.Calls.INCOMING_TYPE, mapper.map(record(CallType.INCOMING)).systemType)
    }

    @Test
    fun outgoing_mapsToAndroidOutgoingType() {
        assertEquals(CallLog.Calls.OUTGOING_TYPE, mapper.map(record(CallType.OUTGOING)).systemType)
    }

    @Test
    fun missed_mapsToAndroidMissedType() {
        assertEquals(CallLog.Calls.MISSED_TYPE, mapper.map(record(CallType.MISSED)).systemType)
    }

    @Test
    fun rejected_mapsToAndroidRejectedType() {
        assertEquals(CallLog.Calls.REJECTED_TYPE, mapper.map(record(CallType.REJECTED)).systemType)
    }

    @Test
    fun dateRemainsMillisecondsAndDurationRemainsSeconds() {
        val mapped = mapper.map(record(CallType.OUTGOING))

        assertEquals(1_725_000_123_456L, mapped.dateMillis)
        assertEquals(321L, mapped.durationSeconds)
    }

    @Test
    fun phoneAccountMappingUsesRealHandleComponentAndRequestedSlot() {
        val candidates = listOf(
            PhoneAccountCandidate(
                accountId = "7",
                componentName = "com.android.phone/.PhoneAccountService",
                slotIndex = 0
            ),
            PhoneAccountCandidate(
                accountId = "9",
                componentName = "com.android.services.telephony/.TelephonyConnectionService",
                slotIndex = 1
            )
        )

        val selected = PhoneAccountMapper.select(candidates, SimSlot.SIM_2)

        assertEquals("9", selected?.accountId)
        assertEquals(
            "com.android.services.telephony/.TelephonyConnectionService",
            selected?.componentName
        )
    }

    @Test
    fun hiddenSimDoesNotMapPhoneAccount() {
        val selected = PhoneAccountMapper.select(
            listOf(PhoneAccountCandidate("7", "package/class", 0)),
            SimSlot.HIDDEN
        )

        assertNull(selected)
    }

    private fun record(type: CallType) = GeneratedCall(
        phoneNumber = " 13800138000 ",
        callType = type,
        startTimestamp = 1_725_000_123_456L,
        durationSeconds = 321,
        simSlot = SimSlot.SIM_1
    )
}
