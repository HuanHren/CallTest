package com.example.callloggenerator.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.example.callloggenerator.CallLogApplication
import com.example.callloggenerator.data.systemcalllog.SystemCallLogRepository
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogRecord
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object PermissionRequired : HomeUiState
    data object Loading : HomeUiState
    data object Empty : HomeUiState
    data class Content(val records: List<SystemCallLogRecord>) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

class HomeViewModel(
    private val repository: SystemCallLogRepository
) : ViewModel() {
    private val mutableUiState = MutableStateFlow<HomeUiState>(HomeUiState.PermissionRequired)
    val uiState: StateFlow<HomeUiState> = mutableUiState.asStateFlow()
    val query = MutableStateFlow("")
    val callType = MutableStateFlow<CallType?>(null)
    private var readPermissionGranted = false
    private var refreshJob: Job? = null

    fun onReadPermission(granted: Boolean) {
        readPermissionGranted = granted
        if (granted) refresh(immediate = true)
        else mutableUiState.value = HomeUiState.PermissionRequired
    }

    fun setQuery(value: String) {
        query.value = value
        refresh(immediate = false)
    }

    fun setCallType(value: CallType?) {
        callType.value = value
        refresh(immediate = true)
    }

    fun refresh(immediate: Boolean = true) {
        if (!readPermissionGranted) return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (!immediate) delay(150)
            mutableUiState.value = HomeUiState.Loading
            runCatching { repository.readRecords(query.value, callType.value) }
                .onSuccess { records ->
                    mutableUiState.value = if (records.isEmpty()) HomeUiState.Empty
                    else HomeUiState.Content(records)
                }
                .onFailure { error ->
                    mutableUiState.value = if (error is SecurityException) {
                        HomeUiState.PermissionRequired
                    } else {
                        HomeUiState.Error(error.message ?: "读取系统通话记录失败")
                    }
                }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val application = checkNotNull(
                    extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) as CallLogApplication
                return HomeViewModel(application.container.systemCallLogRepository) as T
            }
        }
    }
}
