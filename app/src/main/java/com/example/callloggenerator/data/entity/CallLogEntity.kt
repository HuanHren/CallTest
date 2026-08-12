package com.example.callloggenerator.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "call_logs",
    indices = [
        Index(value = ["startTimestamp"]),
        Index(value = ["name"]),
        Index(value = ["phoneNumber"])
    ]
)
data class CallLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val callType: String,
    val startTimestamp: Long,
    val durationSeconds: Long,
    val simSlot: String,
    val location: String,
    val avatarUri: String?,
    val isAnswered: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)
