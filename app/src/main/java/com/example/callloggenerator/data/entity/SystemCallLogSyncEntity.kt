package com.example.callloggenerator.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "system_call_log_syncs",
    indices = [
        Index(value = ["localRecordId"], unique = true),
        Index(value = ["fingerprint"])
    ]
)
data class SystemCallLogSyncEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val localRecordId: Long,
    val systemUri: String,
    val fingerprint: String,
    val syncedAt: Long
)
