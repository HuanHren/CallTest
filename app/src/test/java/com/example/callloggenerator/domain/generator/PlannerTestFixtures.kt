package com.example.callloggenerator.domain.generator

import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

internal fun batchParams(
    count: Int = 10,
    numbers: List<String> = listOf("A", "B", "C"),
    selection: NumberSelectionMode = NumberSelectionMode.SEQUENTIAL,
    application: SlotApplicationMode = SlotApplicationMode.REPEAT_DAILY,
    startDate: LocalDate = LocalDate.of(2026, 8, 1),
    endDate: LocalDate = startDate,
    dateRule: DateRule = DateRule.EVERY_DAY,
    mode: TimeGenerationMode = TimeGenerationMode.RANDOM_INTERVAL,
    slots: List<TimeSlot> = listOf(TimeSlot(LocalTime.of(9, 0), LocalTime.of(18, 0))),
    intervalStart: LocalDateTime = startDate.atTime(9, 0),
    minInterval: Long = 3,
    maxInterval: Long = 3,
    minDuration: Long = 10,
    maxDuration: Long = 10,
    typeStrategy: CallTypeStrategy = CallTypeStrategy.Fixed(CallType.OUTGOING),
    simStrategy: SimStrategy = SimStrategy.Fixed(SimSlot.SIM_1),
    availableSims: Set<SimSlot> = setOf(SimSlot.SIM_1, SimSlot.SIM_2)
) = BatchGenerationParams(
    numberSource = NumberSource.Specified(numbers, selection, application),
    requestedCount = count,
    startDate = startDate,
    endDate = endDate,
    dateRule = dateRule,
    timeGenerationMode = mode,
    timeSlots = slots,
    intervalStart = intervalStart,
    minIntervalSeconds = minInterval,
    maxIntervalSeconds = maxInterval,
    minDurationSeconds = minDuration,
    maxDurationSeconds = maxDuration,
    callTypeStrategy = typeStrategy,
    simStrategy = simStrategy,
    availableSimSlots = availableSims
)

internal fun GenerationPlanResult.calls(): List<GeneratedCall> =
    (this as GenerationPlanResult.Success).calls

internal class CyclingRandomSource : RandomSource {
    private var counter = 0L
    override fun nextLong(fromInclusive: Long, toInclusive: Long): Long {
        val size = toInclusive - fromInclusive + 1
        return fromInclusive + (counter++ % size)
    }
}
