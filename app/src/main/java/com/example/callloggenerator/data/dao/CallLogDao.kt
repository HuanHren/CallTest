package com.example.callloggenerator.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.callloggenerator.data.entity.CallLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CallLogDao {
    @Query(
        """
        SELECT * FROM call_logs
        WHERE :query = ''
           OR name LIKE '%' || :query || '%' COLLATE NOCASE
           OR phoneNumber LIKE '%' || :query || '%'
           OR location LIKE '%' || :query || '%' COLLATE NOCASE
        ORDER BY startTimestamp DESC
        """
    )
    fun observeAll(query: String = ""): Flow<List<CallLogEntity>>

    @Query("SELECT * FROM call_logs WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<CallLogEntity?>

    @Query("SELECT * FROM call_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CallLogEntity?

    @Query("SELECT * FROM call_logs ORDER BY startTimestamp DESC")
    suspend fun getAll(): List<CallLogEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(record: CallLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(records: List<CallLogEntity>): List<Long>

    @Update
    suspend fun update(record: CallLogEntity)

    @Delete
    suspend fun delete(record: CallLogEntity)

    @Query("DELETE FROM call_logs")
    suspend fun deleteAll()
}
