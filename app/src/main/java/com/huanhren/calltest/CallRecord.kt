package com.huanhren.calltest

data class CallRecord(
    val id: Long,
    val number: String,
    val dateMillis: Long,
    val durationSeconds: Long,
    val type: Int,
)

data class CallDraft(
    val number: String,
    val dateMillis: Long,
    val durationSeconds: Long,
    val type: Int,
)
