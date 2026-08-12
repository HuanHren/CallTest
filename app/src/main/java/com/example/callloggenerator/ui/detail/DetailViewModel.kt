package com.example.callloggenerator.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.callloggenerator.CallLogApplication
import com.example.callloggenerator.data.repository.CallLogRepository
import com.example.callloggenerator.domain.model.CallLog
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogCapability
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogDeleteResult
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogSyncInfo
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogSyncService
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogWriteResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface DetailUiState {
    data object Loading : DetailUiState
    data class Content(val record: CallLog) : DetailUiState
    data class Error(val message: String) : DetailUiState
}

sealed interface DetailEvent {
    data object Deleted : DetailEvent
    data class Copied(val newRecordId: Long) : DetailEvent
    data class Error(val message: String) : DetailEvent
}

sealed interface SystemCallLogOperationState {
    data object Idle : SystemCallLogOperationState
    data class Loading(val message: String) : SystemCallLogOperationState
    data class WriteFinished(val result: SystemCallLogWriteResult) : SystemCallLogOperationState
    data class DeleteFinished(val result: SystemCallLogDeleteResult) : SystemCallLogOperationState
    data class Diagnosis(val capability: SystemCallLogCapability) : SystemCallLogOperationState
}

class DetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: CallLogRepository,
    private val systemSyncService: SystemCallLogSyncService
) : ViewModel() {
    private val recordId = checkNotNull(savedStateHandle.get<Long>("recordId"))
    private val eventsChannel = Channel<DetailEvent>(Channel.BUFFERED)
    val events = eventsChannel.receiveAsFlow()
    private val mutableSystemState = MutableStateFlow<SystemCallLogOperationState>(
        SystemCallLogOperationState.Idle
    )
    val systemState = mutableSystemState.asStateFlow()
    val syncInfo: StateFlow<SystemCallLogSyncInfo?> = systemSyncService.observeSync(recordId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val uiState: StateFlow<DetailUiState> = repository.observeRecord(recordId)
        .map<CallLog?, DetailUiState> { record ->
            record?.let(DetailUiState::Content) ?: DetailUiState.Error("找不到这条通话记录")
        }
        .onStart { emit(DetailUiState.Loading) }
        .catch { emit(DetailUiState.Error(it.message ?: "读取记录失败")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState.Loading)

    fun delete(record: CallLog) {
        viewModelScope.launch {
            runCatching { repository.delete(record) }
                .onSuccess { eventsChannel.send(DetailEvent.Deleted) }
                .onFailure { eventsChannel.send(DetailEvent.Error(it.message ?: "删除失败")) }
        }
    }

    fun copy(record: CallLog) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            runCatching {
                repository.insert(record.copy(id = 0, createdAt = now, updatedAt = now))
            }.onSuccess { newId ->
                eventsChannel.send(DetailEvent.Copied(newId))
            }.onFailure {
                eventsChannel.send(DetailEvent.Error(it.message ?: "复制失败"))
            }
        }
    }

    fun writeToSystem(record: CallLog) {
        if (mutableSystemState.value is SystemCallLogOperationState.Loading) return
        mutableSystemState.value = SystemCallLogOperationState.Loading("正在写入并回读验证…")
        viewModelScope.launch {
            mutableSystemState.value = SystemCallLogOperationState.WriteFinished(
                systemSyncService.syncOne(record)
            )
        }
    }

    fun deleteFromSystem() {
        if (mutableSystemState.value is SystemCallLogOperationState.Loading) return
        mutableSystemState.value = SystemCallLogOperationState.Loading("正在删除本 App 写入的系统记录…")
        viewModelScope.launch {
            mutableSystemState.value = SystemCallLogOperationState.DeleteFinished(
                systemSyncService.deleteSynced(recordId)
            )
        }
    }

    fun inspectSystemProvider() {
        if (mutableSystemState.value is SystemCallLogOperationState.Loading) return
        mutableSystemState.value = SystemCallLogOperationState.Loading("正在读取系统 Provider schema…")
        viewModelScope.launch {
            mutableSystemState.value = SystemCallLogOperationState.Diagnosis(
                systemSyncService.inspect()
            )
        }
    }

    fun reportPermissionDenied(missingPermissions: List<String>) {
        mutableSystemState.value = SystemCallLogOperationState.WriteFinished(
            SystemCallLogWriteResult.PermissionDenied(missingPermissions)
        )
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val application = checkNotNull(
                    extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) as CallLogApplication
                return DetailViewModel(
                    extras.createSavedStateHandle(),
                    application.container.callLogRepository,
                    application.container.systemCallLogSyncService
                ) as T
            }
        }
    }
}
