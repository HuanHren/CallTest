package com.example.callloggenerator.data.backup

import com.example.callloggenerator.data.entity.CallLogEntity

enum class ImportStrategy {
    APPEND,
    REPLACE
}

data class CallLogFingerprint(
    val phoneNumber: String,
    val startTimestamp: Long,
    val durationSeconds: Long,
    val callType: String
)

fun CallLogEntity.fingerprint() = CallLogFingerprint(
    phoneNumber = phoneNumber.trim(),
    startTimestamp = startTimestamp,
    durationSeconds = durationSeconds,
    callType = callType
)

data class ImportPreview(
    val totalRecords: Int,
    val validRecords: Int,
    val invalidRecords: Int,
    val duplicateRecords: Int,
    val earliestTimestamp: Long?,
    val latestTimestamp: Long?,
    val callTypeStatistics: Map<String, Int>,
    val validationErrors: List<String>
)

class PreparedImport internal constructor(
    val preview: ImportPreview,
    internal val appendRecords: List<CallLogEntity>,
    internal val replaceRecords: List<CallLogEntity>
)

data class ImportResult(
    val importedRecords: Int,
    val skippedDuplicates: Int,
    val strategy: ImportStrategy
)
