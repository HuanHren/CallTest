package com.example.callloggenerator.data.repository

import com.example.callloggenerator.data.dao.GenerationPresetDao
import com.example.callloggenerator.data.entity.GenerationPresetEntity
import com.example.callloggenerator.domain.generator.BatchContactTemplate
import com.example.callloggenerator.domain.generator.BatchGenerationParams
import com.example.callloggenerator.domain.generator.CallTypeStrategy
import com.example.callloggenerator.domain.generator.DateRule
import com.example.callloggenerator.domain.generator.GenerationPreset
import com.example.callloggenerator.domain.generator.NumberSelectionMode
import com.example.callloggenerator.domain.generator.NumberSource
import com.example.callloggenerator.domain.generator.SimStrategy
import com.example.callloggenerator.domain.generator.SlotApplicationMode
import com.example.callloggenerator.domain.generator.TimeGenerationMode
import com.example.callloggenerator.domain.generator.TimeSlot
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class OfflineGenerationPresetRepository(
    private val dao: GenerationPresetDao
) : GenerationPresetRepository {
    override fun observePresets(): Flow<List<GenerationPreset>> =
        dao.observeAll().map { entities -> entities.map(GenerationPresetEntity::toDomain) }

    override suspend fun save(preset: GenerationPreset): Long {
        val name = preset.name.trim()
        require(name.isNotEmpty()) { "请输入模板名称" }
        val now = System.currentTimeMillis()
        val existing = dao.getByName(name)
        val entity = preset.toEntity().copy(
            id = existing?.id ?: preset.id,
            name = name,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        return if (existing == null && preset.id == 0L) {
            dao.insert(entity)
        } else {
            dao.update(entity)
            entity.id
        }
    }

    override suspend fun delete(preset: GenerationPreset) = dao.delete(preset.toEntity())
}

private fun GenerationPreset.toEntity() = GenerationPresetEntity(
    id = id,
    name = name,
    payload = batchParams?.toJson()?.toString() ?: JSONObject()
        .put("version", 1)
        .put("contacts", JSONArray().apply {
            contacts.forEach { contact ->
                put(JSONObject()
                    .put("name", contact.name)
                    .put("phoneNumber", contact.phoneNumber)
                    .put("location", contact.location)
                    .put("weight", contact.weight))
            }
        })
        .put("callTypeWeights", JSONObject().apply {
            callTypeWeights.forEach { (type, weight) -> put(type.name, weight) }
        })
        .put("simWeights", JSONObject().apply {
            simWeights.forEach { (slot, weight) -> put(slot.name, weight) }
        })
        .put("dailyMin", dailyMin)
        .put("dailyMax", dailyMax)
        .put("minDurationSeconds", minDurationSeconds)
        .put("maxDurationSeconds", maxDurationSeconds)
        .toString(),
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun GenerationPresetEntity.toDomain(): GenerationPreset {
    val root = JSONObject(payload)
    val version = root.getInt("version")
    if (version == 2) {
        return GenerationPreset(
            id = id,
            name = name,
            batchParams = root.toBatchParams(),
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }
    require(version == 1) { "不支持的模板版本" }
    val contactsJson = root.getJSONArray("contacts")
    val contacts = List(contactsJson.length()) { index ->
        contactsJson.getJSONObject(index).let {
            BatchContactTemplate(
                name = it.getString("name"),
                phoneNumber = it.getString("phoneNumber"),
                location = it.getString("location"),
                weight = it.getInt("weight")
            )
        }
    }
    val typeJson = root.getJSONObject("callTypeWeights")
    val simJson = root.getJSONObject("simWeights")
    return GenerationPreset(
        id = id,
        name = name,
        contacts = contacts,
        callTypeWeights = CallType.entries.associateWith { typeJson.optInt(it.name, 0) },
        simWeights = SimSlot.entries.associateWith { simJson.optInt(it.name, 0) },
        dailyMin = root.getInt("dailyMin"),
        dailyMax = root.getInt("dailyMax"),
        minDurationSeconds = root.getLong("minDurationSeconds"),
        maxDurationSeconds = root.getLong("maxDurationSeconds"),
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

private fun BatchGenerationParams.toJson() = JSONObject()
    .put("version", 2)
    .put("numberSource", when (val source = numberSource) {
        is NumberSource.Specified -> JSONObject()
            .put("kind", "SPECIFIED")
            .put("numbers", JSONArray(source.numbers))
            .put("selection", source.selectionMode.name)
            .put("application", source.applicationMode.name)
        is NumberSource.RegionRandom -> JSONObject()
            .put("kind", "REGION")
            .put("province", source.province)
            .put("city", source.city)
    })
    .put("requestedCount", requestedCount)
    .put("startDate", startDate.toString())
    .put("endDate", endDate.toString())
    .put("dateRule", dateRule.name)
    .put("timeMode", timeGenerationMode.name)
    .put("timeSlots", JSONArray().apply {
        timeSlots.forEach { put(JSONObject().put("start", it.start.toString()).put("end", it.end.toString())) }
    })
    .put("intervalStart", intervalStart.toString())
    .put("minInterval", minIntervalSeconds)
    .put("maxInterval", maxIntervalSeconds)
    .put("minDuration", minDurationSeconds)
    .put("maxDuration", maxDurationSeconds)
    .put("callType", when (val strategy = callTypeStrategy) {
        is CallTypeStrategy.Fixed -> JSONObject().put("kind", "FIXED").put("type", strategy.type.name)
        is CallTypeStrategy.Weighted -> JSONObject().put("kind", "WEIGHTED").put(
            "weights", JSONObject().apply { strategy.weights.forEach { (type, weight) -> put(type.name, weight) } }
        )
    })
    .put("sim", when (val strategy = simStrategy) {
        is SimStrategy.Fixed -> JSONObject().put("kind", "FIXED").put("slot", strategy.slot.name)
        SimStrategy.RandomAvailable -> JSONObject().put("kind", "RANDOM")
    })
    .put("availableSims", JSONArray(availableSimSlots.map(SimSlot::name)))

private fun JSONObject.toBatchParams(): BatchGenerationParams {
    val sourceJson = getJSONObject("numberSource")
    val source = if (sourceJson.getString("kind") == "SPECIFIED") {
        val array = sourceJson.getJSONArray("numbers")
        NumberSource.Specified(
            numbers = List(array.length(), array::getString),
            selectionMode = NumberSelectionMode.valueOf(sourceJson.getString("selection")),
            applicationMode = SlotApplicationMode.valueOf(sourceJson.getString("application"))
        )
    } else NumberSource.RegionRandom(
        sourceJson.optString("province").takeIf(String::isNotBlank),
        sourceJson.optString("city").takeIf(String::isNotBlank)
    )
    val slots = getJSONArray("timeSlots").let { array ->
        List(array.length()) { index ->
            array.getJSONObject(index).let {
                TimeSlot(LocalTime.parse(it.getString("start")), LocalTime.parse(it.getString("end")))
            }
        }
    }
    val typeJson = getJSONObject("callType")
    val typeStrategy = if (typeJson.getString("kind") == "FIXED") {
        CallTypeStrategy.Fixed(CallType.valueOf(typeJson.getString("type")))
    } else {
        val weights = typeJson.getJSONObject("weights")
        CallTypeStrategy.Weighted(CallType.entries.associateWith { weights.optInt(it.name, 0) })
    }
    val simJson = getJSONObject("sim")
    val simStrategy = if (simJson.getString("kind") == "FIXED") {
        SimStrategy.Fixed(SimSlot.valueOf(simJson.getString("slot")))
    } else SimStrategy.RandomAvailable
    val sims = getJSONArray("availableSims")
    return BatchGenerationParams(
        numberSource = source,
        requestedCount = getInt("requestedCount"),
        startDate = LocalDate.parse(getString("startDate")),
        endDate = LocalDate.parse(getString("endDate")),
        dateRule = DateRule.valueOf(getString("dateRule")),
        timeGenerationMode = TimeGenerationMode.valueOf(getString("timeMode")),
        timeSlots = slots,
        intervalStart = LocalDateTime.parse(getString("intervalStart")),
        minIntervalSeconds = getLong("minInterval"),
        maxIntervalSeconds = getLong("maxInterval"),
        minDurationSeconds = getLong("minDuration"),
        maxDurationSeconds = getLong("maxDuration"),
        callTypeStrategy = typeStrategy,
        simStrategy = simStrategy,
        availableSimSlots = List(sims.length()) { SimSlot.valueOf(sims.getString(it)) }.toSet()
    )
}
