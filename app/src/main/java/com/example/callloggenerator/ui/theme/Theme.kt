package com.example.callloggenerator.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = CallBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E2FF),
    onPrimaryContainer = Color(0xFF001A42),
    background = CallSurface,
    surface = Color.White,
    surfaceVariant = Color(0xFFE2E2EC),
    error = MissedRed
)

private val DarkColors = darkColorScheme(
    primary = CallBlueDark,
    onPrimary = Color(0xFF002E69),
    primaryContainer = Color(0xFF164584),
    onPrimaryContainer = Color(0xFFD9E2FF),
    background = CallSurfaceDark,
    surface = Color(0xFF191C20),
    surfaceVariant = Color(0xFF44474F),
    error = MissedRedDark
)

@Composable
fun CallLogGeneratorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colors,
        typography = androidx.compose.material3.Typography(),
        content = content
    )
}
