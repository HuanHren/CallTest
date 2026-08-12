package com.example.callloggenerator.data.repository

import com.example.callloggenerator.domain.generator.GenerationPreset
import kotlinx.coroutines.flow.Flow

interface GenerationPresetRepository {
    fun observePresets(): Flow<List<GenerationPreset>>
    suspend fun save(preset: GenerationPreset): Long
    suspend fun delete(preset: GenerationPreset)
}
