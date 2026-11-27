package com.letobank.companion

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

private val TuiColors = darkColorScheme(
    primary = Color(0xFF4FD6E3),
    onPrimary = Color(0xFF04181B),
    primaryContainer = Color(0xFF0E3A40),
    onPrimaryContainer = Color(0xFFA9F1F8),
    secondary = Color(0xFF58C98A),
    onSecondary = Color(0xFF06180E),
    background = Color(0xFF0B0E12),
    onBackground = Color(0xFFC9D1D9),
    surface = Color(0xFF0F141A),
    onSurface = Color(0xFFC9D1D9),
    surfaceVariant = Color(0xFF141A22),
    onSurfaceVariant = Color(0xFF7C8A9C),
    outline = Color(0xFF2A3440),
    error = Color(0xFFF7768E),
    onError = Color(0xFF1A0A0F),
)

private val Zero = RoundedCornerShape(0.dp)

private val TuiShapes = Shapes(
    extraSmall = Zero,
    small = Zero,
    medium = Zero,
    large = Zero,
    extraLarge = Zero,
)

@Composable
fun LetoBankTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TuiColors,
        typography = Typography(fontFamily = FontFamily.Monospace),
        shapes = TuiShapes,
        content = content,
    )
}
