package com.example.callloggenerator.domain.systemcalllog

import com.example.callloggenerator.domain.model.CallLog
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot

data class PhoneAccountMapping(
    val accountId: String,
    val componentName: String
)

data class PhoneAccountCandidate(
    val accountId: String,
    val componentName: String,
    val slotIndex: Int?
)

object PhoneAccountMapper {
    fun select(candidates: List<PhoneAccountCandidate>, simSlot: SimSlot): PhoneAccountMapping? {
        val targetSlot = when (simSlot) {
            SimSlot.SIM_1 -> 0
            SimSlot.SIM_2 -> 1
            SimSlot.HIDDEN -> return null
        }
        val candidate = candidates.firstOrNull { it.slotIndex == targetSlot }
            ?: candidates.getOrNull(targetSlot)
            ?: return null
        return PhoneAccountMapping(candidate.accountId, candidate.componentName)
    }
}

data class MappedSystemCallLog(
    val number: String,
    val dateMillis: Long,
    val durationSeconds: Long,
    val systemType: Int,
    val isNew: Int,
    val phoneAccount: PhoneAccountMapping?
)

data class VerifiedSystemCallLog(
    val number: String,
    val dateMillis: Long,
    val durationSeconds: Long,
    val systemType: Int
)

sealed interface SystemCallLogWriteResult {
    data class Success(val uri: String, val verified: VerifiedSystemCallLog) : SystemCallLogWriteResult
    data class AlreadySynced(val uri: String) : SystemCallLogWriteResult
    data class PermissionDenied(val missingPermissions: List<String>) : SystemCallLogWriteResult
    data object ProviderUnavailable : SystemCallLogWriteResult
    data object InsertReturnedNull : SystemCallLogWriteResult
    data class VerificationFailed(val uri: String, val reason: String) : SystemCallLogWriteResult
    data class SecurityError(val message: String) : SystemCallLogWriteResult
    data class InvalidRecord(val message: String) : SystemCallLogWriteResult
    data class UnknownError(val message: String) : SystemCallLogWriteResult
}

sealed interface SystemCallLogDeleteResult {
    data object Success : SystemCallLogDeleteResult
    data object NotTracked : SystemCallLogDeleteResult
    data class PermissionDenied(val missingPermissions: List<String>) : SystemCallLogDeleteResult
    data class SecurityError(val message: String) : SystemCallLogDeleteResult
    data class Failed(val message: String) : SystemCallLogDeleteResult
}

data class SystemDeviceInfo(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdk: Int,
    val miuiVersion: String?,
    val abis: List<String>
)

data class InspectedSystemCall(
    val fields: Map<String, String?>
)

data class SystemCallLogRecord(
    val id: Long,
    val number: String,
    val cachedName: String?,
    val dateMillis: Long,
    val durationSeconds: Long,
    val callType: CallType?,
    val rawSystemType: Int,
    val phoneAccountId: String?,
    val phoneAccountComponentName: String?,
    val geocodedLocation: String?
)

data class SystemCallLogCapability(
    val device: SystemDeviceInfo,
    val readPermissionGranted: Boolean,
    val writePermissionGranted: Boolean,
    val providerAvailable: Boolean,
    val availableColumns: List<String>,
    val importantFieldPresence: Map<String, Boolean>,
    val recentCalls: List<InspectedSystemCall>,
    val diagnosticError: String? = null
)

fun CallLog.systemFingerprint(): String = listOf(
    phoneNumber.trim(),
    startTimestamp.toString(),
    durationSeconds.toString(),
    callType.name
).joinToString("|")

fun CallType.toSystemCallType(): Int = when (this) {
    CallType.INCOMING -> android.provider.CallLog.Calls.INCOMING_TYPE
    CallType.OUTGOING -> android.provider.CallLog.Calls.OUTGOING_TYPE
    CallType.MISSED -> android.provider.CallLog.Calls.MISSED_TYPE
    CallType.REJECTED -> android.provider.CallLog.Calls.REJECTED_TYPE
}
