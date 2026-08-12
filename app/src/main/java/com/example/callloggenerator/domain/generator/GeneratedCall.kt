package com.example.callloggenerator.domain.generator

import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot

/** A validated, in-memory call waiting to be written to the system provider. */
data class GeneratedCall(
    val phoneNumber: String,
    val startTimestamp: Long,
    val durationSeconds: Long,
    val callType: CallType,
    val simSlot: SimSlot
)

data class SingleGenerationParams(
    val phoneNumber: String,
    val startTimestamp: Long,
    val durationSeconds: Long,
    val callType: CallType,
    val simSlot: SimSlot
)

sealed interface SingleGenerationResult {
    data class Ready(val call: GeneratedCall, val isFuture: Boolean) : SingleGenerationResult
    data class Invalid(val message: String) : SingleGenerationResult
}

class CallGenerationEngine(
    private val nowProvider: () -> Long = System::currentTimeMillis
) {
    fun prepareSingle(params: SingleGenerationParams): SingleGenerationResult {
        val number = params.phoneNumber.trim()
        val error = when {
            number.isEmpty() -> "请输入电话号码"
            number.length > MAX_NUMBER_LENGTH -> "电话号码内容过长"
            number.any { it == '\u0000' || it == '\n' || it == '\r' } -> "电话号码包含非法字符"
            params.startTimestamp < 0 -> "通话日期时间无效"
            params.durationSeconds < 0 -> "通话时长不能为负数"
            else -> null
        }
        if (error != null) return SingleGenerationResult.Invalid(error)

        val systemDuration = when (params.callType) {
            CallType.MISSED, CallType.REJECTED -> 0L
            CallType.INCOMING, CallType.OUTGOING -> params.durationSeconds
        }
        return SingleGenerationResult.Ready(
            call = GeneratedCall(
                phoneNumber = number,
                startTimestamp = params.startTimestamp,
                durationSeconds = systemDuration,
                callType = params.callType,
                simSlot = params.simSlot
            ),
            isFuture = params.startTimestamp > nowProvider()
        )
    }

    private companion object {
        const val MAX_NUMBER_LENGTH = 128
    }
}
