package com.letobank.companion

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LetoBankColors = darkColorScheme(
    primary = Color(0xFF58C98A),
    onPrimary = Color(0xFF08170E),
    primaryContainer = Color(0xFF1F4A32),
    onPrimaryContainer = Color(0xFFB9F2D0),
    secondary = Color(0xFF7AA2F7),
    onSecondary = Color(0xFF0B1526),
    background = Color(0xFF12161C),
    onBackground = Color(0xFFE6E8EC),
    surface = Color(0xFF1B1F27),
    onSurface = Color(0xFFE6E8EC),
    surfaceVariant = Color(0xFF232936),
    onSurfaceVariant = Color(0xFFA9B0BE),
    outline = Color(0xFF3A4150),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2A0A0A),
)

@Composable
fun LetoBankTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LetoBankColors, content = content)
}
