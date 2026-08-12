package com.example.callloggenerator.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.callloggenerator.security.BiometricAuthenticator

@Composable
fun AuthenticationRoute(
    onBack: () -> Unit,
    onUnlocked: () -> Unit,
    viewModel: AuthenticationViewModel = viewModel(factory = AuthenticationViewModel.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val event by viewModel.event.collectAsStateWithLifecycle()
    val activity = requireNotNull(LocalActivity.current) as FragmentActivity
    val authenticator = BiometricAuthenticator(activity)

    LaunchedEffect(Unit) { viewModel.setBiometricAvailable(authenticator.isAvailable()) }
    LaunchedEffect(event) {
        if (event == AuthEvent.Unlocked) {
            viewModel.consumeEvent()
            onUnlocked()
        }
    }
    AuthenticationScreen(
        state = state,
        onBack = onBack,
        onPinChange = viewModel::setPin,
        onSubmit = viewModel::submit,
        onBiometric = {
            authenticator.authenticate(viewModel::biometricSucceeded, viewModel::biometricError)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticationScreen(
    state: AuthenticationUiState,
    onBack: () -> Unit,
    onPinChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBiometric: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("身份验证") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回计算器")
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    when (state.mode) {
                        AuthMode.CREATE -> "首次使用：创建 6 位 PIN"
                        AuthMode.CONFIRM -> "再次输入 PIN 以确认"
                        AuthMode.VERIFY -> "输入 PIN 进入高级功能"
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                OutlinedTextField(
                    value = state.pin,
                    onValueChange = onPinChange,
                    label = { Text("6 位 PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = state.error != null,
                    supportingText = state.error?.let { message -> { Text(message) } },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Button(
                    onClick = onSubmit,
                    enabled = !state.isWorking,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    if (state.isWorking) CircularProgressIndicator(strokeWidth = 2.dp)
                    else Text(if (state.mode == AuthMode.CREATE) "下一步" else "确认")
                }
                if (state.mode == AuthMode.VERIFY && state.biometricAvailable) {
                    OutlinedButton(onClick = onBiometric, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Text("使用指纹或设备凭据")
                    }
                }
            }
        }
    }
}
