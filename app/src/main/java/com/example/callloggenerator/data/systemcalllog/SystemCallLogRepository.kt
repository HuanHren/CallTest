package com.example.callloggenerator.data.systemcalllog

import com.example.callloggenerator.domain.generator.GeneratedCall
import com.example.callloggenerator.domain.model.SimSlot
import com.example.callloggenerator.domain.systemcalllog.PhoneAccountMapping
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogCapability
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogDeleteResult
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogRecord
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogWriteResult

interface SystemCallLogRepository {
    suspend fun writeAndVerify(
        record: GeneratedCall,
        phoneAccount: PhoneAccountMapping?
    ): SystemCallLogWriteResult
    suspend fun deleteTrackedUri(systemUri: String): SystemCallLogDeleteResult
    suspend fun inspectCapability(): SystemCallLogCapability
    suspend fun resolvePhoneAccount(simSlot: SimSlot): PhoneAccountMapping?
    suspend fun availableSimSlots(): Set<SimSlot>
    suspend fun readRecords(query: String, callType: com.example.callloggenerator.domain.model.CallType?): List<SystemCallLogRecord>
}
