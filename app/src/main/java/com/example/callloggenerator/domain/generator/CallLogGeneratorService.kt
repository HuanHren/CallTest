package com.example.callloggenerator.domain.generator

import com.example.callloggenerator.domain.model.CallLog
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random

class CallLogGeneratorService(
    private val random: Random = Random.Default,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val nowProvider: () -> Long = System::currentTimeMillis
) {
    fun generate(params: BatchGenerateParams): List<CallLog> {
        params.validate()?.let { throw IllegalArgumentException(it) }
        val now = nowProvider()
        return generateSequence(params.startDate) { date ->
            date.plusDays(1).takeUnless { it > params.endDate }
        }.flatMap { date ->
            val count = random.nextInt(params.dailyMin, params.dailyMax + 1)
            generateSequence {
                val contact = random.pickWeighted(params.contacts) { it.weight }
                val callType = random.pickWeighted(params.callTypeWeights.entries.toList()) { it.value }.key
                val simSlot = random.pickWeighted(params.simWeights.entries.toList()) { it.value }.key
                val secondOfDay = random.nextInt(SECONDS_PER_DAY)
                val timestamp = date.atStartOfDay(zoneId)
                    .plusSeconds(secondOfDay.toLong())
                    .toInstant()
                    .toEpochMilli()
                CallLog(
                    name = contact.name.trim(),
                    phoneNumber = contact.phoneNumber.trim(),
                    callType = callType,
                    startTimestamp = timestamp,
                    durationSeconds = durationFor(callType, params),
                    simSlot = simSlot,
                    location = contact.location.trim(),
                    avatarUri = "initial://name",
                    isAnswered = callType.isAnswered,
                    createdAt = now,
                    updatedAt = now
                )
            }.take(count)
        }.toList()
    }

    fun summarize(records: List<CallLog>): GenerationSummary {
        val dates = records.map {
            Instant.ofEpochMilli(it.startTimestamp).atZone(zoneId).toLocalDate()
        }
        return GenerationSummary(
            totalRecords = records.size,
            callTypeStatistics = records.groupingBy(CallLog::callType).eachCount(),
            simStatistics = records.groupingBy(CallLog::simSlot).eachCount(),
            contactCount = records.map { it.phoneNumber }.distinct().size,
            startDate = dates.minOrNull(),
            endDate = dates.maxOrNull()
        )
    }

    private fun durationFor(type: CallType, params: BatchGenerateParams): Long = when (type) {
        CallType.MISSED, CallType.REJECTED -> 0L
        CallType.INCOMING, CallType.OUTGOING -> random.nextLongInclusive(
            params.minDurationSeconds,
            params.maxDurationSeconds
        )
    }

    private fun <T> Random.pickWeighted(items: List<T>, weight: (T) -> Int): T {
        val totalWeight = items.sumOf { weight(it).toLong() }
        require(totalWeight > 0) { "权重合计必须大于 0" }
        var target = nextLong(totalWeight)
        items.forEach { item ->
            target -= weight(item).toLong()
            if (target < 0) return item
        }
        return items.last()
    }

    private companion object {
        const val SECONDS_PER_DAY = 24 * 60 * 60
    }
}

private fun Random.nextLongInclusive(from: Long, untilInclusive: Long): Long {
    if (from == untilInclusive) return from
    if (untilInclusive == Long.MAX_VALUE) {
        while (true) {
            val candidate = nextLong()
            if (candidate >= from) return candidate
        }
    }
    return nextLong(from, untilInclusive + 1)
}
