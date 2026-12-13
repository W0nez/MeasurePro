package com.measurepro.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.measurepro.app.data.ThemeMode

private val Light = lightColorScheme(
    primary = Color(0xFF1F5FBF), secondary = Color(0xFF8A6400),
    background = Color(0xFFF7F8FA), surface = Color(0xFFF7F8FA)
)
private val Dark = darkColorScheme(
    primary = Color(0xFF9CC2FF), secondary = Color(0xFFFFC53D),
    background = Color(0xFF111316), surface = Color(0xFF111316)
)

@Composable
fun MeasureProTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
