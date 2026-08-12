package com.example.callloggenerator.domain.generator

import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import com.example.callloggenerator.domain.validation.validateContactName
import com.example.callloggenerator.domain.validation.validatePhoneNumber
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class BatchContactTemplate(
    val name: String,
    val phoneNumber: String,
    val location: String = "",
    val weight: Int = 1
) {
    fun validate(index: Int): String? = when {
        validateContactName(name) != null -> "第 ${index + 1} 个联系人：${validateContactName(name)}"
        validatePhoneNumber(phoneNumber) != null -> "第 ${index + 1} 个联系人：${validatePhoneNumber(phoneNumber)}"
        weight <= 0 -> "第 ${index + 1} 个联系人权重必须大于 0"
        weight > MAX_WEIGHT -> "第 ${index + 1} 个联系人权重不能超过 $MAX_WEIGHT"
        else -> null
    }

    private companion object { const val MAX_WEIGHT = 1_000_000 }
}

data class BatchGenerateParams(
    val contacts: List<BatchContactTemplate>,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val dailyMin: Int,
    val dailyMax: Int,
    val callTypeWeights: Map<CallType, Int>,
    val simWeights: Map<SimSlot, Int>,
    val minDurationSeconds: Long,
    val maxDurationSeconds: Long
) {
    fun validate(): String? = when {
        contacts.isEmpty() -> "请至少添加一个联系人"
        contacts.mapIndexedNotNull { index, contact -> contact.validate(index) }.isNotEmpty() ->
            contacts.mapIndexedNotNull { index, contact -> contact.validate(index) }.first()
        endDate < startDate -> "结束日期不能早于开始日期"
        dailyMin < 0 || dailyMax < dailyMin -> "每天数量范围无效"
        dailyMax > MAX_DAILY_COUNT -> "每天最多生成 $MAX_DAILY_COUNT 条记录"
        estimatedMaximumRecords() > MAX_TOTAL_COUNT -> "一次最多生成 $MAX_TOTAL_COUNT 条记录"
        callTypeWeights.values.any { it < 0 } || callTypeWeights.values.sumOf(Int::toLong) <= 0L ->
            "通话类型权重必须至少有一项大于 0"
        simWeights.values.any { it < 0 } || simWeights.values.sumOf(Int::toLong) <= 0L ->
            "SIM 权重必须至少有一项大于 0"
        minDurationSeconds < 0 || maxDurationSeconds < minDurationSeconds -> "持续时间范围无效"
        else -> null
    }

    private fun estimatedMaximumRecords(): Long =
        (ChronoUnit.DAYS.between(startDate, endDate) + 1) * dailyMax.toLong()

    private companion object {
        const val MAX_DAILY_COUNT = 100_000
        const val MAX_TOTAL_COUNT = 100_000L
    }
}

data class GenerationSummary(
    val totalRecords: Int,
    val callTypeStatistics: Map<CallType, Int>,
    val simStatistics: Map<SimSlot, Int>,
    val contactCount: Int,
    val startDate: LocalDate?,
    val endDate: LocalDate?
)
