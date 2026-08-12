package com.example.callloggenerator.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.example.callloggenerator.CallLogApplication
import com.example.callloggenerator.security.PinRepository
import com.example.callloggenerator.security.SessionLockManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AuthMode { CREATE, CONFIRM, VERIFY }

data class AuthenticationUiState(
    val mode: AuthMode,
    val pin: String = "",
    val error: String? = null,
    val isWorking: Boolean = false,
    val biometricAvailable: Boolean = false
)

sealed interface AuthEvent { data object Unlocked : AuthEvent }

class AuthenticationViewModel(
    private val pinRepository: PinRepository,
    private val sessionLockManager: SessionLockManager
) : ViewModel() {
    private var firstPin: CharArray? = null
    private val mutableState = MutableStateFlow(
        AuthenticationUiState(if (pinRepository.hasPin()) AuthMode.VERIFY else AuthMode.CREATE)
    )
    val state: StateFlow<AuthenticationUiState> = mutableState.asStateFlow()
    private val mutableEvent = MutableStateFlow<AuthEvent?>(null)
    val event: StateFlow<AuthEvent?> = mutableEvent.asStateFlow()

    fun setBiometricAvailable(value: Boolean) {
        mutableState.value = mutableState.value.copy(biometricAvailable = value)
    }

    fun setPin(value: String) {
        mutableState.value = mutableState.value.copy(
            pin = value.filter(Char::isDigit).take(6),
            error = null
        )
    }

    fun submit() {
        val state = mutableState.value
        if (state.pin.length != 6) {
            mutableState.value = state.copy(error = "请输入 6 位 PIN")
            return
        }
        when (state.mode) {
            AuthMode.CREATE -> {
                firstPin?.fill('\u0000')
                firstPin = state.pin.toCharArray()
                mutableState.value = state.copy(mode = AuthMode.CONFIRM, pin = "", error = null)
            }
            AuthMode.CONFIRM -> {
                val original = firstPin ?: return
                val confirmation = state.pin.toCharArray()
                val matches = original.contentEquals(confirmation)
                confirmation.fill('\u0000')
                if (!matches) {
                    mutableState.value = state.copy(pin = "", error = "两次 PIN 不一致")
                    return
                }
                mutableState.value = state.copy(isWorking = true)
                viewModelScope.launch {
                    runCatching {
                        withContext(Dispatchers.Default) { pinRepository.setPin(state.pin.toCharArray()) }
                    }.onSuccess {
                        original.fill('\u0000')
                        firstPin = null
                        unlock()
                    }.onFailure { error ->
                        mutableState.value = state.copy(
                            pin = "",
                            isWorking = false,
                            error = error.message ?: "安全存储 PIN 失败"
                        )
                    }
                }
            }
            AuthMode.VERIFY -> {
                mutableState.value = state.copy(isWorking = true)
                viewModelScope.launch {
                    val valid = withContext(Dispatchers.Default) {
                        pinRepository.verify(state.pin.toCharArray())
                    }
                    if (valid) unlock()
                    else mutableState.value = state.copy(pin = "", isWorking = false, error = "PIN 错误")
                }
            }
        }
    }

    fun biometricSucceeded() = unlock()
    fun biometricError(message: String) {
        mutableState.value = mutableState.value.copy(error = message)
    }

    fun consumeEvent() { mutableEvent.value = null }

    private fun unlock() {
        sessionLockManager.unlock()
        mutableState.value = mutableState.value.copy(isWorking = false, pin = "")
        mutableEvent.value = AuthEvent.Unlocked
    }

    override fun onCleared() {
        firstPin?.fill('\u0000')
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val app = checkNotNull(extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) as CallLogApplication
                return AuthenticationViewModel(app.container.pinRepository, app.container.sessionLockManager) as T
            }
        }
    }
}
