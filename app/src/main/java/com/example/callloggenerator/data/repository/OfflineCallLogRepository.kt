package com.example.callloggenerator.data.repository

import com.example.callloggenerator.data.dao.CallLogDao
import com.example.callloggenerator.data.entity.CallLogEntity
import com.example.callloggenerator.domain.model.CallLog
import com.example.callloggenerator.domain.model.CallLogSortOption
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class OfflineCallLogRepository(
    private val dao: CallLogDao
) : CallLogRepository {
    override fun observeRecords(
        query: String,
        sortOption: CallLogSortOption
    ): Flow<List<CallLog>> = dao.observeAll(query.trim()).map { records ->
        records.map(CallLogEntity::toDomain).sortedWith(sortOption.comparator)
    }

    override fun observeRecord(id: Long): Flow<CallLog?> =
        dao.observeById(id).map { it?.toDomain() }

    override suspend fun getRecord(id: Long): CallLog? = dao.getById(id)?.toDomain()

    override suspend fun insert(record: CallLog): Long = dao.insert(record.toEntity())

    override suspend fun insertAll(records: List<CallLog>): List<Long> =
        dao.insertAll(records.map(CallLog::toEntity))

    override suspend fun update(record: CallLog) = dao.update(record.toEntity())

    override suspend fun delete(record: CallLog) = dao.delete(record.toEntity())
}

private val CallLogSortOption.comparator: Comparator<CallLog>
    get() = when (this) {
        CallLogSortOption.TIME_DESC -> compareByDescending(CallLog::startTimestamp)
        CallLogSortOption.TIME_ASC -> compareBy(CallLog::startTimestamp)
        CallLogSortOption.NAME_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER, CallLog::name)
        CallLogSortOption.NAME_DESC -> compareByDescending(String.CASE_INSENSITIVE_ORDER, CallLog::name)
        CallLogSortOption.DURATION_DESC -> compareByDescending(CallLog::durationSeconds)
        CallLogSortOption.DURATION_ASC -> compareBy(CallLog::durationSeconds)
    }

private fun CallLogEntity.toDomain() = CallLog(
    id = id,
    name = name,
    phoneNumber = phoneNumber,
    callType = callType.toEnumOrDefault(CallType.INCOMING),
    startTimestamp = startTimestamp,
    durationSeconds = durationSeconds,
    simSlot = simSlot.toEnumOrDefault(SimSlot.HIDDEN),
    location = location,
    avatarUri = avatarUri,
    isAnswered = isAnswered,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun CallLog.toEntity() = CallLogEntity(
    id = id,
    name = name,
    phoneNumber = phoneNumber,
    callType = callType.name,
    startTimestamp = startTimestamp,
    durationSeconds = durationSeconds,
    simSlot = simSlot.name,
    location = location,
    avatarUri = avatarUri,
    isAnswered = isAnswered,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private inline fun <reified T : Enum<T>> String.toEnumOrDefault(default: T): T =
    enumValues<T>().firstOrNull { it.name == this } ?: default
