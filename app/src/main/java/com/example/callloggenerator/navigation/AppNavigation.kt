package com.example.callloggenerator.navigation

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.callloggenerator.CallLogApplication
import com.example.callloggenerator.security.SessionLockState
import com.example.callloggenerator.ui.auth.AuthenticationRoute
import com.example.callloggenerator.ui.calculator.CalculatorRoute

/**
 * The public calculator deliberately does not create a NavHost. This keeps Room, CallLog and the
 * protected feature graph out of the cold-start path on low-end devices.
 */
private enum class RootDestination { CALCULATOR, AUTH, SETTINGS, PROTECTED }

@Composable
fun AppNavigation() {
    val activity = requireNotNull(LocalActivity.current)
    val app = activity.application as CallLogApplication
    val lockManager = app.container.sessionLockManager
    val preferences = app.container.privacyPreferences
    val lockState by lockManager.state.collectAsStateWithLifecycle()
    var destination by remember { mutableStateOf(RootDestination.CALCULATOR) }

    val sensitiveScreen = destination == RootDestination.AUTH ||
        destination == RootDestination.PROTECTED
    DisposableEffect(sensitiveScreen, preferences.blockScreenshots) {
        if (sensitiveScreen && preferences.blockScreenshots) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    fun returnToCalculator() {
        lockManager.lock()
        destination = RootDestination.CALCULATOR
    }

    when (destination) {
        RootDestination.CALCULATOR -> CalculatorRoute(
            onAdvanced = {
                destination = if (lockState == SessionLockState.UNLOCKED) {
                    RootDestination.PROTECTED
                } else {
                    RootDestination.AUTH
                }
            },
            onSettings = { destination = RootDestination.SETTINGS }
        )

        RootDestination.SETTINGS -> {
            BackHandler { destination = RootDestination.CALCULATOR }
            PublicCalculatorSettings(onBack = { destination = RootDestination.CALCULATOR })
        }

        RootDestination.AUTH -> {
            BackHandler { returnToCalculator() }
            AuthenticationRoute(
                onBack = ::returnToCalculator,
                onUnlocked = { destination = RootDestination.PROTECTED }
            )
        }

        RootDestination.PROTECTED -> {
            // This synchronous guard prevents even a single protected frame after a timeout.
            if (lockState == SessionLockState.UNLOCKED) {
                ProtectedNavigation(
                    app = app,
                    activity = activity,
                    onReturnCalculator = ::returnToCalculator
                )
            } else {
                BackHandler { returnToCalculator() }
                AuthenticationRoute(
                    onBack = ::returnToCalculator,
                    onUnlocked = { destination = RootDestination.PROTECTED }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PublicCalculatorSettings(onBack: () -> Unit) {
    androidx.compose.material3.Scaffold(
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = { androidx.compose.material3.Text("计算器设置") },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = onBack) {
                        androidx.compose.material3.Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                }
            )
        }
    ) { padding ->
        androidx.compose.material3.Text(
            "当前使用标准十进制计算与基本运算。",
            modifier = androidx.compose.ui.Modifier.padding(padding).padding(20.dp)
        )
    }
}
