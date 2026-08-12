package com.example.callloggenerator.domain.generator

import com.example.callloggenerator.domain.model.CallLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GeneratedPreviewStore {
    private val mutableRecords = MutableStateFlow<List<CallLog>>(emptyList())
    val records: StateFlow<List<CallLog>> = mutableRecords.asStateFlow()

    fun replace(records: List<CallLog>) {
        mutableRecords.value = records
    }
}
