package com.example.callloggenerator.domain.model

data class CallLog(
    val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val callType: CallType,
    val startTimestamp: Long,
    val durationSeconds: Long,
    val simSlot: SimSlot,
    val location: String,
    val avatarUri: String? = null,
    val isAnswered: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

enum class CallType(val label: String) {
    INCOMING("呼入"),
    OUTGOING("呼出"),
    MISSED("未接"),
    REJECTED("拒接");

    val isAnswered: Boolean
        get() = this == INCOMING || this == OUTGOING
}

enum class SimSlot(val label: String) {
    SIM_1("SIM 1"),
    SIM_2("SIM 2"),
    HIDDEN("不显示")
}
