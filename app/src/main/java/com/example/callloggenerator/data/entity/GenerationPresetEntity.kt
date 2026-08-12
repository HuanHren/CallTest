package com.example.callloggenerator.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "generation_presets",
    indices = [Index(value = ["name"], unique = true)]
)
data class GenerationPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val payload: String,
    val createdAt: Long,
    val updatedAt: Long
)
