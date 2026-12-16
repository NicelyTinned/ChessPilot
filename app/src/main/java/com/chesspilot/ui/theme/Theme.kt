package com.chesspilot.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.chesspilot.preferences.ThemeMode

private val Dark = darkColorScheme(
    primary = Color(0xFF81C784), onPrimary = Color(0xFF00210A),
    background = Color(0xFF111413), surface = Color(0xFF1A1E1C),
    surfaceVariant = Color(0xFF252A27),
)
private val Light = lightColorScheme(primary = Color(0xFF2E7D32))

@Composable
fun ChessPilotTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
