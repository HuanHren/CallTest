package com.example.callloggenerator.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.callloggenerator.ui.backup.DataManagementRoute
import com.example.callloggenerator.ui.batch.BatchGenerateRoute
import com.example.callloggenerator.ui.detail.CallDetailRoute
import com.example.callloggenerator.ui.demo.DemoRoute
import com.example.callloggenerator.ui.editor.EditorRoute
import com.example.callloggenerator.ui.home.HomeRoute

private const val HOME = "home"
private const val ADD = "add"
private const val EDIT = "edit/{recordId}"
private const val DETAIL = "detail/{recordId}"
private const val BATCH = "batch"
private const val DATA_MANAGEMENT = "data-management"
private const val DEMO = "demo"

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = HOME) {
        composable(HOME) {
            HomeRoute(
                onSingleGenerate = { navController.navigate(ADD) },
                onBatchGenerate = { navController.navigate(BATCH) }
            )
        }
        composable(ADD) {
            EditorRoute(onBack = navController::navigateUp)
        }
        composable(
            route = EDIT,
            arguments = listOf(navArgument("recordId") { type = NavType.LongType })
        ) {
            EditorRoute(onBack = navController::navigateUp)
        }
        composable(
            route = DETAIL,
            arguments = listOf(navArgument("recordId") { type = NavType.LongType })
        ) {
            CallDetailRoute(
                onBack = navController::navigateUp,
                onEdit = { id -> navController.navigate("edit/$id") },
                onCopy = { id -> navController.navigate("edit/$id") }
            )
        }
        composable(BATCH) {
            BatchGenerateRoute(
                onBack = navController::navigateUp
            )
        }
        composable(DATA_MANAGEMENT) {
            DataManagementRoute(onBack = navController::navigateUp)
        }
        composable(DEMO) {
            DemoRoute(onBack = navController::navigateUp)
        }
    }
}
