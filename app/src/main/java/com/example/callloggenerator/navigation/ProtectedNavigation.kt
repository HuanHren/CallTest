package com.example.callloggenerator.navigation

import androidx.activity.compose.BackHandler
import android.app.Activity
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.callloggenerator.CallLogApplication
import com.example.callloggenerator.ui.backup.DataManagementRoute
import com.example.callloggenerator.ui.batch.BatchGenerateRoute
import com.example.callloggenerator.ui.editor.EditorRoute
import com.example.callloggenerator.ui.home.HomeRoute
import com.example.callloggenerator.ui.protectedtools.AboutPrivacyScreen
import com.example.callloggenerator.ui.protectedtools.PrivacySettingsScreen
import com.example.callloggenerator.ui.protectedtools.ProtectedHomeScreen

private const val PROTECTED_HOME = "protected/home"
private const val SINGLE = "protected/single"
private const val BATCH = "protected/batch"
private const val RECORDS = "protected/records"
private const val DATA = "protected/data"
private const val PRIVACY_SETTINGS = "protected/settings"
private const val ABOUT = "protected/about"

/** Loaded only after authentication, keeping the feature-heavy graph off the calculator startup. */
@androidx.compose.runtime.Composable
internal fun ProtectedNavigation(
    app: CallLogApplication,
    activity: Activity,
    onReturnCalculator: () -> Unit
) {
    val navController = rememberNavController()
    val lockManager = app.container.sessionLockManager
    val preferences = app.container.privacyPreferences

    NavHost(navController, startDestination = PROTECTED_HOME) {
        composable(PROTECTED_HOME) {
            BackHandler(onBack = onReturnCalculator)
            ProtectedHomeScreen(
                onReturnCalculator = onReturnCalculator,
                onSingle = { navController.navigate(SINGLE) },
                onBatch = { navController.navigate(BATCH) },
                onRecords = { navController.navigate(RECORDS) },
                onTemplates = { navController.navigate(BATCH) },
                onData = { navController.navigate(DATA) },
                onSettings = { navController.navigate(PRIVACY_SETTINGS) },
                onAbout = { navController.navigate(ABOUT) }
            )
        }
        composable(SINGLE) {
            EditorRoute(onBack = navController::navigateUp)
        }
        composable(BATCH) {
            BatchGenerateRoute(onBack = navController::navigateUp)
        }
        composable(RECORDS) {
            HomeRoute(
                onSingleGenerate = { navController.navigate(SINGLE) },
                onBatchGenerate = { navController.navigate(BATCH) }
            )
        }
        composable(DATA) {
            DataManagementRoute(onBack = navController::navigateUp)
        }
        composable(PRIVACY_SETTINGS) {
            PrivacySettingsScreen(
                preferences = preferences,
                lockManager = lockManager,
                onBack = navController::navigateUp,
                onSecureChanged = { enabled ->
                    if (enabled) {
                        activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        activity.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            )
        }
        composable(ABOUT) {
            AboutPrivacyScreen(onBack = navController::navigateUp)
        }
    }
}
