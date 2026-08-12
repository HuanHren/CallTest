package com.example.callloggenerator.domain.systemcalllog

import com.example.callloggenerator.data.systemcalllog.SystemCallLogRepository
import com.example.callloggenerator.domain.generator.GeneratedCall
import com.example.callloggenerator.domain.model.SimSlot

data class BatchSystemWriteFailure(
    val index: Int,
    val maskedNumber: String,
    val reason: String
)

data class BatchSystemWriteProgress(
    val completed: Int,
    val requested: Int,
    val success: Int,
    val failed: Int
)

data class BatchSystemWriteResult(
    val requested: Int,
    val success: Int,
    val failed: Int,
    val failures: List<BatchSystemWriteFailure>
)

class BatchSystemCallLogService(
    private val repository: SystemCallLogRepository
) {
    suspend fun write(
        calls: List<GeneratedCall>,
        onProgress: (BatchSystemWriteProgress) -> Unit
    ): BatchSystemWriteResult {
        val ordered = calls.sortedBy(GeneratedCall::startTimestamp)
        val accounts = mutableMapOf<SimSlot, PhoneAccountMapping?>()
        val failures = mutableListOf<BatchSystemWriteFailure>()
        var success = 0
        ordered.forEachIndexed { index, call ->
            val account = if (accounts.containsKey(call.simSlot)) accounts[call.simSlot]
            else repository.resolvePhoneAccount(call.simSlot).also { accounts[call.simSlot] = it }
            val result = runCatching { repository.writeAndVerify(call, account) }
                .getOrElse { SystemCallLogWriteResult.UnknownError(it.message ?: "未知写入异常") }
            if (result is SystemCallLogWriteResult.Success) {
                success++
            } else {
                failures += BatchSystemWriteFailure(
                    index = index + 1,
                    maskedNumber = call.phoneNumber.maskNumber(),
                    reason = result.reasonText()
                )
            }
            onProgress(
                BatchSystemWriteProgress(
                    completed = index + 1,
                    requested = ordered.size,
                    success = success,
                    failed = failures.size
                )
            )
        }
        return BatchSystemWriteResult(ordered.size, success, failures.size, failures)
    }
}

private fun String.maskNumber(): String = when {
    length <= 4 -> "****"
    length <= 7 -> take(2) + "***" + takeLast(2)
    else -> take(3) + "****" + takeLast(4)
}

private fun SystemCallLogWriteResult.reasonText(): String = when (this) {
    is SystemCallLogWriteResult.Success -> "成功"
    is SystemCallLogWriteResult.AlreadySynced -> "已存在"
    is SystemCallLogWriteResult.PermissionDenied -> "缺少权限：${missingPermissions.joinToString()}"
    SystemCallLogWriteResult.ProviderUnavailable -> "系统通话记录服务不可用"
    SystemCallLogWriteResult.InsertReturnedNull -> "系统没有返回写入结果"
    is SystemCallLogWriteResult.VerificationFailed -> "回读失败：$reason"
    is SystemCallLogWriteResult.SecurityError -> "安全错误：$message"
    is SystemCallLogWriteResult.InvalidRecord -> "记录无效：$message"
    is SystemCallLogWriteResult.UnknownError -> message
}
