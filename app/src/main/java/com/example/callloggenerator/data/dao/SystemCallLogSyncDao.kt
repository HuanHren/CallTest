package com.example.callloggenerator.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.callloggenerator.data.entity.SystemCallLogSyncEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SystemCallLogSyncDao {
    @Query("SELECT * FROM system_call_log_syncs WHERE localRecordId = :localRecordId LIMIT 1")
    fun observeByLocalRecordId(localRecordId: Long): Flow<SystemCallLogSyncEntity?>

    @Query("SELECT * FROM system_call_log_syncs WHERE localRecordId = :localRecordId LIMIT 1")
    suspend fun getByLocalRecordId(localRecordId: Long): SystemCallLogSyncEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SystemCallLogSyncEntity): Long

    @Delete
    suspend fun delete(entity: SystemCallLogSyncEntity)
}
