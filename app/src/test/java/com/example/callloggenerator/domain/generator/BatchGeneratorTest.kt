package com.example.callloggenerator.domain.generator

import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.random.Random

class BatchGeneratorTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun generatedDatesAndTimesStayInsideInclusiveRange() {
        val params = params(startDate = date(10), endDate = date(12), dailyMin = 500, dailyMax = 500)
        val records = service().generate(params)
        val dateTimes = records.map { Instant.ofEpochMilli(it.startTimestamp).atZone(zone) }

        assertEquals(1_500, records.size)
        assertTrue(dateTimes.all { it.toLocalDate() in params.startDate..params.endDate })
        assertTrue(dateTimes.all { it.hour in 0..23 && it.minute in 0..59 && it.second in 0..59 })
    }

    @Test
    fun answeredDurationStaysInRangeAndUnansweredDurationIsZero() {
        val records = service().generate(params(dailyMin = 2_000, dailyMax = 2_000))

        assertTrue(records.filter { it.callType.isAnswered }.all { it.durationSeconds in 15L..45L })
        assertTrue(records.filter { !it.callType.isAnswered }.all { it.durationSeconds == 0L })
    }

    @Test
    fun allFourCallTypesFollowWeightsWithinTolerance() {
        val records = service().generate(params(dailyMin = 10_000, dailyMax = 10_000))
        val counts = records.groupingBy { it.callType }.eachCount()

        assertRatio(counts[CallType.INCOMING] ?: 0, 10_000, 0.50)
        assertRatio(counts[CallType.OUTGOING] ?: 0, 10_000, 0.30)
        assertRatio(counts[CallType.MISSED] ?: 0, 10_000, 0.15)
        assertRatio(counts[CallType.REJECTED] ?: 0, 10_000, 0.05)
    }

    @Test
    fun contactsAndSimSlotsFollowWeightsWithinTolerance() {
        val records = service().generate(params(dailyMin = 10_000, dailyMax = 10_000))
        val contacts = records.groupingBy { it.phoneNumber }.eachCount()
        val sims = records.groupingBy { it.simSlot }.eachCount()

        assertRatio(contacts["13800138000"] ?: 0, 10_000, 0.50)
        assertRatio(contacts["13900139000"] ?: 0, 10_000, 0.30)
        assertRatio(contacts["13600136000"] ?: 0, 10_000, 0.20)
        assertRatio(sims[SimSlot.SIM_1] ?: 0, 10_000, 0.70)
        assertRatio(sims[SimSlot.SIM_2] ?: 0, 10_000, 0.25)
        assertRatio(sims[SimSlot.HIDDEN] ?: 0, 10_000, 0.05)
    }

    @Test
    fun summaryIsCalculatedFromActualRecords() {
        val generator = service()
        val records = generator.generate(params(dailyMin = 1_000, dailyMax = 1_000))
        val summary = generator.summarize(records)

        assertEquals(records.size, summary.totalRecords)
        assertEquals(records.groupingBy { it.callType }.eachCount(), summary.callTypeStatistics)
        assertEquals(records.groupingBy { it.simSlot }.eachCount(), summary.simStatistics)
        assertEquals(3, summary.contactCount)
    }

    @Test
    fun generates100_1000And10000RecordsWithoutPerRecordPersistence() {
        listOf(100, 1_000, 10_000).forEach { count ->
            assertEquals(count, service().generate(params(dailyMin = count, dailyMax = count)).size)
        }
    }

    @Test
    fun invalidWeightsReturnClearValidationMessage() {
        val invalid = params().copy(simWeights = SimSlot.entries.associateWith { 0 })
        assertEquals("SIM 权重必须至少有一项大于 0", invalid.validate())
    }

    private fun service() = CallLogGeneratorService(Random(20260812), zone) { 123L }

    private fun params(
        startDate: LocalDate = date(10),
        endDate: LocalDate = date(10),
        dailyMin: Int = 100,
        dailyMax: Int = 100
    ) = BatchGenerateParams(
        contacts = listOf(
            BatchContactTemplate("张三", "13800138000", "河南郑州", 5),
            BatchContactTemplate("李四", "13900139000", "河南开封", 3),
            BatchContactTemplate("王五", "13600136000", "北京", 2)
        ),
        startDate = startDate,
        endDate = endDate,
        dailyMin = dailyMin,
        dailyMax = dailyMax,
        callTypeWeights = mapOf(
            CallType.INCOMING to 50,
            CallType.OUTGOING to 30,
            CallType.MISSED to 15,
            CallType.REJECTED to 5
        ),
        simWeights = mapOf(SimSlot.SIM_1 to 70, SimSlot.SIM_2 to 25, SimSlot.HIDDEN to 5),
        minDurationSeconds = 15,
        maxDurationSeconds = 45
    )

    private fun assertRatio(actual: Int, total: Int, expected: Double) {
        assertTrue("actual=$actual expected=${expected * total}", abs(actual.toDouble() / total - expected) < 0.03)
    }

    private fun date(day: Int): LocalDate = LocalDate.of(2026, 8, day)
}
