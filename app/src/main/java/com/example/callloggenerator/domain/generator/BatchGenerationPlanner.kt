package com.example.callloggenerator.domain.generator

import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class BatchGenerationPlanner(
    private val random: RandomSource = KotlinRandomSource(),
    private val workdayCalendar: WorkdayCalendarProvider = WeekdayFallbackWorkdayProvider,
    private val regionRepository: NumberRegionRepository = EmptyNumberRegionRepository,
    private val zoneId: ZoneId = ZoneId.systemDefault()
) {
    fun plan(params: BatchGenerationParams): GenerationPlanResult {
        validate(params)?.let { return GenerationPlanResult.InvalidParams(it) }
        val dates = validDates(params)
        if (dates.isEmpty()) return GenerationPlanResult.InsufficientTimeCapacity(params.requestedCount, 0)
        val numbers = when (val source = params.numberSource) {
            is NumberSource.Specified -> normalizeNumbers(source.numbers)
            is NumberSource.RegionRandom -> regionRepository.numbers(source.province, source.city)
                .map(String::trim).filter(String::isNotEmpty).distinct()
        }
        if (numbers.isEmpty()) {
            val reason = if (params.numberSource is NumberSource.RegionRandom) {
                "未配置可靠的号码归属地数据源，请改用指定号码或安装可信数据集"
            } else "请至少输入一个有效号码"
            return GenerationPlanResult.InvalidParams(reason)
        }
        val specified = params.numberSource as? NumberSource.Specified
        if (specified?.applicationMode == SlotApplicationMode.UNIQUE_IN_RANGE &&
            params.requestedCount > numbers.size
        ) return GenerationPlanResult.InsufficientNumberCapacity(params.requestedCount, numbers.size)

        val theoreticalCapacity = theoreticalCapacity(params, dates)
        if (theoreticalCapacity < params.requestedCount) {
            return GenerationPlanResult.InsufficientTimeCapacity(
                params.requestedCount,
                theoreticalCapacity
            )
        }
        var scheduled = emptyList<PlannedCall>()
        for (attempt in 0 until MAX_PLAN_ATTEMPTS) {
            val candidate = when (params.timeGenerationMode) {
                TimeGenerationMode.RANDOM_WITHIN_SLOTS -> planRandomWithinSlots(params, dates)
                TimeGenerationMode.RANDOM_INTERVAL -> planRandomInterval(params, dates)
            }
            if (candidate.size > scheduled.size) scheduled = candidate
            if (scheduled.size == params.requestedCount) break
        }
        if (scheduled.size < params.requestedCount) {
            return GenerationPlanResult.InsufficientTimeCapacity(params.requestedCount, scheduled.size)
        }

        val orderedNumbers = if (specified?.selectionMode == NumberSelectionMode.RANDOM) {
            numbers.toMutableList().also { it.shuffleWith(random) }
        } else numbers
        val calls = scheduled.sortedBy(PlannedCall::start).mapIndexed { index, item ->
            val number = when (specified?.applicationMode) {
                SlotApplicationMode.UNIQUE_IN_RANGE -> orderedNumbers[index]
                else -> orderedNumbers[index % orderedNumbers.size]
            }
            GeneratedCall(
                phoneNumber = number,
                startTimestamp = item.start.atZone(zoneId).toInstant().toEpochMilli(),
                durationSeconds = item.duration,
                callType = item.type,
                simSlot = item.sim
            )
        }
        return GenerationPlanResult.Success(calls)
    }

    private fun planRandomWithinSlots(
        params: BatchGenerationParams,
        dates: List<LocalDate>
    ): List<PlannedCall> {
        val free = dates.flatMap { date ->
            params.timeSlots.map { slot -> MutableWindow(date.atTime(slot.start), date.atTime(slot.end)) }
        }.toMutableList()
        val result = mutableListOf<PlannedCall>()
        repeat(params.requestedCount) {
            var placed = false
            for (attempt in 0 until MAX_ATTEMPTS_PER_CALL) {
                if (free.isEmpty()) break
                val type = pickType(params.callTypeStrategy)
                val duration = duration(type, params)
                val candidates = free.filter { it.seconds >= duration }
                if (candidates.isEmpty()) continue
                val window = candidates[random.nextInt(0, candidates.lastIndex)]
                val latestOffset = window.seconds - duration
                val offset = random.nextLong(0, latestOffset)
                val start = window.start.plusSeconds(offset)
                val end = start.plusSeconds(duration)
                free.remove(window)
                if (window.start < start) free += MutableWindow(window.start, start)
                if (end < window.end) free += MutableWindow(end, window.end)
                result += PlannedCall(start, duration, type, pickSim(params))
                placed = true
                break
            }
            if (!placed) return result
        }
        return result
    }

    private fun planRandomInterval(
        params: BatchGenerationParams,
        dates: List<LocalDate>
    ): List<PlannedCall> {
        val windows = dates.flatMap { date ->
            params.timeSlots.map { slot -> MutableWindow(date.atTime(slot.start), date.atTime(slot.end)) }
        }.sortedBy(MutableWindow::start)
        val result = mutableListOf<PlannedCall>()
        var candidate = params.intervalStart
        repeat(params.requestedCount) { index ->
            val type = pickType(params.callTypeStrategy)
            val duration = duration(type, params)
            val aligned = align(candidate, duration, windows) ?: return result
            result += PlannedCall(aligned, duration, type, pickSim(params))
            if (index < params.requestedCount - 1) {
                val gap = random.nextLong(params.minIntervalSeconds, params.maxIntervalSeconds)
                candidate = aligned.plusSeconds(duration + gap)
            }
        }
        return result
    }

    private fun align(
        candidate: LocalDateTime,
        duration: Long,
        windows: List<MutableWindow>
    ): LocalDateTime? {
        windows.forEach { window ->
            val start = if (candidate > window.start) candidate else window.start
            if (!start.plusSeconds(duration).isAfter(window.end)) return start
        }
        return null
    }

    private fun pickType(strategy: CallTypeStrategy): CallType = when (strategy) {
        is CallTypeStrategy.Fixed -> strategy.type
        is CallTypeStrategy.Weighted -> pickWeighted(strategy.weights)
    }

    private fun pickSim(params: BatchGenerationParams): SimSlot = when (val strategy = params.simStrategy) {
        is SimStrategy.Fixed -> strategy.slot
        SimStrategy.RandomAvailable -> params.availableSimSlots.sortedBy(Enum<*>::ordinal).let {
            it[random.nextInt(0, it.lastIndex)]
        }
    }

    private fun duration(type: CallType, params: BatchGenerationParams): Long = when (type) {
        CallType.MISSED, CallType.REJECTED -> 0
        CallType.INCOMING, CallType.OUTGOING -> random.nextLong(
            params.minDurationSeconds,
            params.maxDurationSeconds
        )
    }

    private fun <T> pickWeighted(weights: Map<T, Int>): T {
        val positive = weights.filterValues { it > 0 }
        var target = random.nextLong(1, positive.values.sumOf(Int::toLong))
        positive.forEach { (item, weight) ->
            target -= weight
            if (target <= 0) return item
        }
        return positive.keys.last()
    }

    private fun validDates(params: BatchGenerationParams): List<LocalDate> = buildList {
        var date = params.startDate
        while (!date.isAfter(params.endDate)) {
            if (params.dateRule == DateRule.EVERY_DAY || workdayCalendar.isWorkday(date)) add(date)
            date = date.plusDays(1)
        }
    }

    private fun theoreticalCapacity(params: BatchGenerationParams, dates: List<LocalDate>): Int {
        val windows = dates.flatMap { date ->
            params.timeSlots.map { slot -> MutableWindow(date.atTime(slot.start), date.atTime(slot.end)) }
        }.sortedBy(MutableWindow::start)
        val minimumDuration = minimumPossibleDuration(params)
        if (params.timeGenerationMode == TimeGenerationMode.RANDOM_WITHIN_SLOTS) {
            if (minimumDuration == 0L) return MAX_BATCH_GENERATION
            return windows.sumOf { (it.seconds / minimumDuration).toInt() }
                .coerceAtMost(MAX_BATCH_GENERATION)
        }
        var candidate = params.intervalStart
        var count = 0
        while (count < MAX_BATCH_GENERATION) {
            val aligned = align(candidate, minimumDuration, windows) ?: break
            count++
            candidate = aligned.plusSeconds(minimumDuration + params.minIntervalSeconds)
        }
        return count
    }

    private fun minimumPossibleDuration(params: BatchGenerationParams): Long =
        when (val strategy = params.callTypeStrategy) {
            is CallTypeStrategy.Fixed -> if (
                strategy.type == CallType.MISSED || strategy.type == CallType.REJECTED
            ) 0 else params.minDurationSeconds
            is CallTypeStrategy.Weighted -> if (
                strategy.weights.any { (type, weight) ->
                    weight > 0 && (type == CallType.MISSED || type == CallType.REJECTED)
                }
            ) 0 else params.minDurationSeconds
        }

    private fun validate(params: BatchGenerationParams): String? {
        val slots = params.timeSlots.sortedBy(TimeSlot::start)
        return when {
            params.requestedCount !in 1..MAX_BATCH_GENERATION -> "生成数量必须在 1～$MAX_BATCH_GENERATION 之间"
            params.endDate < params.startDate -> "结束日期不能早于开始日期"
            slots.isEmpty() -> "请至少添加一个生成时段"
            slots.size > MAX_TIME_SLOTS -> "最多支持 $MAX_TIME_SLOTS 个生成时段"
            slots.any { !it.start.isBefore(it.end) } -> "生成时段开始时间必须早于结束时间"
            slots.zipWithNext().any { (previous, next) -> previous.end > next.start } ->
                "生成时段之间不能重叠"
            params.minDurationSeconds < 0 || params.maxDurationSeconds < params.minDurationSeconds ->
                "最短通话时长不能大于最长通话时长"
            params.minIntervalSeconds < 0 || params.maxIntervalSeconds < params.minIntervalSeconds ->
                "最小间隔不能大于最大间隔"
            params.callTypeStrategy is CallTypeStrategy.Weighted &&
                params.callTypeStrategy.weights.values.none { it > 0 } -> "至少一个通话类型权重必须大于 0"
            params.availableSimSlots.isEmpty() -> "设备没有可用电话账户"
            params.simStrategy is SimStrategy.Fixed &&
                params.simStrategy.slot !in params.availableSimSlots -> "所选 SIM 当前不可用"
            else -> null
        }
    }

    companion object {
        const val MAX_ATTEMPTS_PER_CALL = 200
        const val MAX_PLAN_ATTEMPTS = 20
        fun normalizeNumbers(numbers: List<String>): List<String> =
            numbers.map(String::trim).filter(String::isNotEmpty).distinct()
    }
}

private data class PlannedCall(
    val start: LocalDateTime,
    val duration: Long,
    val type: CallType,
    val sim: SimSlot
)

private data class MutableWindow(val start: LocalDateTime, val end: LocalDateTime) {
    val seconds: Long get() = Duration.between(start, end).seconds
}

private fun <T> MutableList<T>.shuffleWith(random: RandomSource) {
    for (index in lastIndex downTo 1) {
        val other = random.nextInt(0, index)
        val value = this[index]
        this[index] = this[other]
        this[other] = value
    }
}
