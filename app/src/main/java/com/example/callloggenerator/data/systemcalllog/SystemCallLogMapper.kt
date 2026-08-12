package com.example.callloggenerator.data.systemcalllog

import android.content.ContentValues
import android.provider.CallLog as AndroidCallLog
import com.example.callloggenerator.domain.generator.GeneratedCall
import com.example.callloggenerator.domain.model.CallLog
import com.example.callloggenerator.domain.systemcalllog.MappedSystemCallLog
import com.example.callloggenerator.domain.systemcalllog.PhoneAccountMapping
import com.example.callloggenerator.domain.systemcalllog.toSystemCallType

class SystemCallLogMapper {
    fun map(record: GeneratedCall, phoneAccount: PhoneAccountMapping? = null): MappedSystemCallLog {
        require(record.phoneNumber.isNotBlank()) { "电话号码不能为空" }
        require(record.startTimestamp >= 0) { "通话时间无效" }
        require(record.durationSeconds >= 0) { "通话时长无效" }
        return MappedSystemCallLog(
            number = record.phoneNumber.trim(),
            dateMillis = record.startTimestamp,
            durationSeconds = record.durationSeconds,
            systemType = record.callType.toSystemCallType(),
            isNew = 1,
            phoneAccount = phoneAccount
        )
    }

    fun map(record: CallLog, phoneAccount: PhoneAccountMapping? = null): MappedSystemCallLog =
        map(record.toGeneratedCall(), phoneAccount)
}

internal fun CallLog.toGeneratedCall() = GeneratedCall(
    phoneNumber = phoneNumber,
    startTimestamp = startTimestamp,
    durationSeconds = durationSeconds,
    callType = callType,
    simSlot = simSlot
)

internal fun MappedSystemCallLog.toContentValues(includePhoneAccount: Boolean): ContentValues =
    ContentValues().apply {
        put(AndroidCallLog.Calls.NUMBER, number)
        put(AndroidCallLog.Calls.DATE, dateMillis)
        put(AndroidCallLog.Calls.DURATION, durationSeconds)
        put(AndroidCallLog.Calls.TYPE, systemType)
        put(AndroidCallLog.Calls.NEW, isNew)
        if (includePhoneAccount) {
            phoneAccount?.let { account ->
                put(AndroidCallLog.Calls.PHONE_ACCOUNT_ID, account.accountId)
                put(AndroidCallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME, account.componentName)
            }
        }
    }
