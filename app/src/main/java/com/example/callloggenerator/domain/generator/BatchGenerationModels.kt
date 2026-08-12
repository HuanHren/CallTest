package com.example.callloggenerator.domain.generator

import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

const val MAX_BATCH_GENERATION = 300
const val MAX_TIME_SLOTS = 5

sealed interface NumberSource {
    data class Specified(
        val numbers: List<String>,
        val selectionMode: NumberSelectionMode,
        val applicationMode: SlotApplicationMode
    ) : NumberSource

    data class RegionRandom(val province: String?, val city: String?) : NumberSource
}

enum class NumberSelectionMode { SEQUENTIAL, RANDOM }
enum class SlotApplicationMode { REPEAT_DAILY, UNIQUE_IN_RANGE }
enum class DateRule { EVERY_DAY, LEGAL_WORKDAY }
enum class TimeGenerationMode { RANDOM_WITHIN_SLOTS, RANDOM_INTERVAL }

data class TimeSlot(val start: LocalTime, val end: LocalTime)

sealed interface CallTypeStrategy {
    data class Fixed(val type: CallType) : CallTypeStrategy
    data class Weighted(val weights: Map<CallType, Int>) : CallTypeStrategy
}

sealed interface SimStrategy {
    data class Fixed(val slot: SimSlot) : SimStrategy
    data object RandomAvailable : SimStrategy
}

data class BatchGenerationParams(
    val numberSource: NumberSource,
    val requestedCount: Int,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val dateRule: DateRule,
    val timeGenerationMode: TimeGenerationMode,
    val timeSlots: List<TimeSlot>,
    val intervalStart: LocalDateTime,
    val minIntervalSeconds: Long,
    val maxIntervalSeconds: Long,
    val minDurationSeconds: Long,
    val maxDurationSeconds: Long,
    val callTypeStrategy: CallTypeStrategy,
    val simStrategy: SimStrategy,
    val availableSimSlots: Set<SimSlot> = setOf(SimSlot.SIM_1, SimSlot.SIM_2)
)

sealed interface GenerationPlanResult {
    data class Success(val calls: List<GeneratedCall>) : GenerationPlanResult
    data class InvalidParams(val reason: String) : GenerationPlanResult
    data class InsufficientTimeCapacity(val requested: Int, val possible: Int?) : GenerationPlanResult
    data class InsufficientNumberCapacity(val requested: Int, val possible: Int) : GenerationPlanResult
}

interface RandomSource {
    fun nextLong(fromInclusive: Long, toInclusive: Long): Long
    fun nextInt(fromInclusive: Int, toInclusive: Int): Int =
        nextLong(fromInclusive.toLong(), toInclusive.toLong()).toInt()
}

class KotlinRandomSource(
    private val random: kotlin.random.Random = kotlin.random.Random.Default
) : RandomSource {
    override fun nextLong(fromInclusive: Long, toInclusive: Long): Long {
        require(toInclusive >= fromInclusive)
        if (fromInclusive == toInclusive) return fromInclusive
        return random.nextLong(fromInclusive, toInclusive + 1)
    }
}

class SeededRandomSource(seed: Int) : RandomSource {
    private val delegate = KotlinRandomSource(kotlin.random.Random(seed))
    override fun nextLong(fromInclusive: Long, toInclusive: Long): Long =
        delegate.nextLong(fromInclusive, toInclusive)
}

interface WorkdayCalendarProvider {
    val strategyLabel: String
    fun isWorkday(date: LocalDate): Boolean
}

/** Explicit fallback; it does not claim to model Chinese statutory holiday adjustments. */
object WeekdayFallbackWorkdayProvider : WorkdayCalendarProvider {
    override val strategyLabel = "当前使用普通工作日规则（周一至周五，不含中国法定调休）"
    override fun isWorkday(date: LocalDate): Boolean = date.dayOfWeek.value in 1..5
}

interface NumberRegionRepository {
    fun numbers(province: String?, city: String?): List<String>
}

/** Replaceable data source. No inaccurate mobile-region dataset is bundled. */
object EmptyNumberRegionRepository : NumberRegionRepository {
    override fun numbers(province: String?, city: String?): List<String> = emptyList()
}
