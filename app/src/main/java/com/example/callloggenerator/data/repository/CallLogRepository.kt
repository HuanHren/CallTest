package com.example.callloggenerator.data.repository

import com.example.callloggenerator.domain.model.CallLog
import com.example.callloggenerator.domain.model.CallLogSortOption
import kotlinx.coroutines.flow.Flow

interface CallLogRepository {
    fun observeRecords(
        query: String = "",
        sortOption: CallLogSortOption = CallLogSortOption.TIME_DESC
    ): Flow<List<CallLog>>
    fun observeRecord(id: Long): Flow<CallLog?>
    suspend fun getRecord(id: Long): CallLog?
    suspend fun insert(record: CallLog): Long
    suspend fun insertAll(records: List<CallLog>): List<Long>
    suspend fun update(record: CallLog)
    suspend fun delete(record: CallLog)
}
