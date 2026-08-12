package com.example.callloggenerator.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.callloggenerator.CallLogApplication
import com.example.callloggenerator.data.repository.CallLogRepository
import com.example.callloggenerator.data.systemcalllog.SystemCallLogRepository
import com.example.callloggenerator.domain.generator.CallGenerationEngine
import com.example.callloggenerator.domain.generator.GeneratedCall
import com.example.callloggenerator.domain.generator.SingleGenerationParams
import com.example.callloggenerator.domain.generator.SingleGenerationResult
import com.example.callloggenerator.domain.model.CallLog
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogWriteResult
import com.example.callloggenerator.domain.validation.validateContactName
import com.example.callloggenerator.domain.validation.validatePhoneNumber
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

data class EditorUiState(
    val isLoading: Boolean = false,
    val name: String = "",
    val phoneNumber: String = "",
    val callType: CallType = CallType.INCOMING,
    val startTimestamp: Long = System.currentTimeMillis(),
    val durationHours: String = "0",
    val durationMinutes: String = "0",
    val durationSeconds: String = "0",
    val simSlot: SimSlot = SimSlot.SIM_1,
    val location: String = "",
    val avatarUsesInitial: Boolean = true,
    val nameError: String? = null,
    val phoneError: String? = null,
    val durationError: String? = null,
    val loadError: String? = null,
    val isSaving: Boolean = false
)

sealed interface EditorEvent {
    data object Saved : EditorEvent
    data class RequestPermissions(val includePhoneState: Boolean) : EditorEvent
    data object FutureConfirmationRequired : EditorEvent
    data class WriteFinished(val result: SystemCallLogWriteResult) : EditorEvent
    data class Error(val message: String) : EditorEvent
}

class EditorViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: CallLogRepository,
    private val systemRepository: SystemCallLogRepository,
    private val generationEngine: CallGenerationEngine
) : ViewModel() {
    private val recordId: Long = savedStateHandle.get<Long>("recordId") ?: 0L
    private var original: CallLog? = null
    private var pendingGeneratedCall: GeneratedCall? = null
    private val _uiState = MutableStateFlow(EditorUiState(isLoading = recordId != 0L))
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val isEditing: Boolean get() = recordId != 0L

    init {
        if (recordId != 0L) loadRecord()
    }

    private fun loadRecord() {
        viewModelScope.launch {
            runCatching { repository.getRecord(recordId) }
                .onSuccess { record ->
                    if (record == null) {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            loadError = "找不到这条通话记录"
                        )
                    } else {
                        original = record
                        _uiState.value = EditorUiState(
                            name = record.name,
                            phoneNumber = record.phoneNumber,
                            callType = record.callType,
                            startTimestamp = record.startTimestamp,
                            durationHours = (record.durationSeconds / 3600).toString(),
                            durationMinutes = ((record.durationSeconds % 3600) / 60).toString(),
                            durationSeconds = (record.durationSeconds % 60).toString(),
                            simSlot = record.simSlot,
                            location = record.location,
                            avatarUsesInitial = record.avatarUri != null
                        )
                    }
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        loadError = it.message ?: "读取记录失败"
                    )
                }
        }
    }

    fun setName(value: String) = update { copy(name = value, nameError = null) }
    fun setPhone(value: String) = update { copy(phoneNumber = value, phoneError = null) }
    fun setCallType(value: CallType) = update { copy(callType = value) }
    fun setTimestamp(value: Long) = update { copy(startTimestamp = value) }
    fun setDurationHours(value: String) = update { copy(durationHours = value.filter(Char::isDigit), durationError = null) }
    fun setDurationMinutes(value: String) = update { copy(durationMinutes = value.filter(Char::isDigit), durationError = null) }
    fun setDurationSeconds(value: String) = update { copy(durationSeconds = value.filter(Char::isDigit), durationError = null) }
    fun setSimSlot(value: SimSlot) = update { copy(simSlot = value) }
    fun setLocation(value: String) = update { copy(location = value) }
    fun setAvatarUsesInitial(value: Boolean) = update { copy(avatarUsesInitial = value) }

    private fun update(transform: EditorUiState.() -> EditorUiState) {
        _uiState.value = _uiState.value.transform()
    }

    fun save(allowFuture: Boolean = false) {
        val state = _uiState.value
        val hours = state.durationHours.toLongOrNull() ?: 0
        val minutes = state.durationMinutes.toLongOrNull() ?: 0
        val seconds = state.durationSeconds.toLongOrNull() ?: 0
        val nameError = if (isEditing) validateContactName(state.name) else null
        val phoneError = if (isEditing) validatePhoneNumber(state.phoneNumber) else null
        val durationError = if (minutes > 59 || seconds > 59) "分钟和秒必须在 0–59 之间" else null
        if (nameError != null || phoneError != null || durationError != null) {
            _uiState.value = state.copy(
                nameError = nameError,
                phoneError = phoneError,
                durationError = durationError
            )
            return
        }

        val duration = hours * 3600 + minutes * 60 + seconds
        if (!isEditing) {
            when (val prepared = generationEngine.prepareSingle(
                SingleGenerationParams(
                    phoneNumber = state.phoneNumber,
                    startTimestamp = state.startTimestamp,
                    durationSeconds = duration,
                    callType = state.callType,
                    simSlot = state.simSlot
                )
            )) {
                is SingleGenerationResult.Invalid -> {
                    _events.trySend(EditorEvent.Error(prepared.message))
                }
                is SingleGenerationResult.Ready -> {
                    if (prepared.isFuture && !allowFuture) {
                        _events.trySend(EditorEvent.FutureConfirmationRequired)
                    } else {
                        pendingGeneratedCall = prepared.call
                        _events.trySend(
                            EditorEvent.RequestPermissions(
                                includePhoneState = prepared.call.simSlot != SimSlot.HIDDEN
                            )
                        )
                    }
                }
            }
            return
        }

        val now = System.currentTimeMillis()
        val existing = original
        val record = CallLog(
            id = existing?.id ?: 0,
            name = state.name.trim(),
            phoneNumber = state.phoneNumber.trim(),
            callType = state.callType,
            startTimestamp = state.startTimestamp,
            durationSeconds = duration,
            simSlot = state.simSlot,
            location = state.location.trim(),
            avatarUri = if (state.avatarUsesInitial) "initial://name" else null,
            isAnswered = state.callType.isAnswered,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )

        _uiState.value = state.copy(isSaving = true)
        viewModelScope.launch {
            runCatching {
                if (existing == null) repository.insert(record) else repository.update(record)
            }.onSuccess {
                _events.send(EditorEvent.Saved)
            }.onFailure {
                _uiState.value = _uiState.value.copy(isSaving = false)
                _events.send(EditorEvent.Error(it.message ?: "保存失败"))
            }
        }
    }

    fun writePreparedToSystem() {
        val record = pendingGeneratedCall ?: return
        if (_uiState.value.isSaving) return
        _uiState.value = _uiState.value.copy(isSaving = true)
        viewModelScope.launch {
            val result = runCatching {
                val phoneAccount = systemRepository.resolvePhoneAccount(record.simSlot)
                systemRepository.writeAndVerify(record, phoneAccount)
            }.getOrElse {
                SystemCallLogWriteResult.UnknownError(it.message ?: "写入系统通话记录失败")
            }
            _uiState.value = _uiState.value.copy(isSaving = false)
            _events.send(EditorEvent.WriteFinished(result))
        }
    }

    fun reportPermissionDenied(missingPermissions: List<String>) {
        _events.trySend(
            EditorEvent.WriteFinished(SystemCallLogWriteResult.PermissionDenied(missingPermissions))
        )
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val application = checkNotNull(
                    extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) as CallLogApplication
                return EditorViewModel(
                    extras.createSavedStateHandle(),
                    application.container.callLogRepository,
                    application.container.systemCallLogRepository,
                    CallGenerationEngine()
                ) as T
            }
        }
    }
}
