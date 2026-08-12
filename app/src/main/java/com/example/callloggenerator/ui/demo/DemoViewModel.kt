package com.example.callloggenerator.ui.demo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.callloggenerator.CallLogApplication
import com.example.callloggenerator.domain.generator.GeneratedPreviewStore
import com.example.callloggenerator.domain.model.CallLog
import kotlinx.coroutines.flow.StateFlow

class DemoViewModel(store: GeneratedPreviewStore) : ViewModel() {
    val records: StateFlow<List<CallLog>> = store.records

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val app = checkNotNull(
                    extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) as CallLogApplication
                return DemoViewModel(app.container.generatedPreviewStore) as T
            }
        }
    }
}
