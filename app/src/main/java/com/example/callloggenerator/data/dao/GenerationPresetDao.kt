package com.example.callloggenerator.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.callloggenerator.data.entity.GenerationPresetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GenerationPresetDao {
    @Query("SELECT * FROM generation_presets ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<GenerationPresetEntity>>

    @Query("SELECT * FROM generation_presets WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): GenerationPresetEntity?

    @Insert
    suspend fun insert(entity: GenerationPresetEntity): Long

    @Update
    suspend fun update(entity: GenerationPresetEntity)

    @Delete
    suspend fun delete(entity: GenerationPresetEntity)
}
