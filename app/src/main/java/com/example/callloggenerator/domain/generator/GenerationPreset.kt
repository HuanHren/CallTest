package com.example.callloggenerator.domain.generator

import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot

data class GenerationPreset(
    val id: Long = 0,
    val name: String,
    val contacts: List<BatchContactTemplate> = emptyList(),
    val callTypeWeights: Map<CallType, Int> = emptyMap(),
    val simWeights: Map<SimSlot, Int> = emptyMap(),
    val dailyMin: Int = 0,
    val dailyMax: Int = 0,
    val minDurationSeconds: Long = 0,
    val maxDurationSeconds: Long = 0,
    val batchParams: BatchGenerationParams? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)
