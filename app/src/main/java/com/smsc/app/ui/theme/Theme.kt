package com.smsc.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Paleta clara inspirada en Material 3 / Google Mensajes
val Blue = Color(0xFF0B57D0)
val BlueContainer = Color(0xFFD3E3FD)
val OnBlueContainer = Color(0xFF041E49)
val IncomingBubble = Color(0xFFE9EEF6)
val OutgoingBubble = Color(0xFFD3E3FD)
val EncryptedGreen = Color(0xFF146C2E)
val ErrorRed = Color(0xFFB3261E)
val HintGray = Color(0xFF5F6368)

private val colors = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = BlueContainer,
    onPrimaryContainer = OnBlueContainer,
    secondaryContainer = Color(0xFFC2E7FF),
    onSecondaryContainer = Color(0xFF001D35),
    background = Color.White,
    onBackground = Color(0xFF1F1F1F),
    surface = Color.White,
    onSurface = Color(0xFF1F1F1F),
    surfaceVariant = Color(0xFFF0F4F9),
    onSurfaceVariant = Color(0xFF444746),
    surfaceContainer = Color(0xFFF0F4F9),
    surfaceContainerHigh = Color(0xFFE9EEF6),
    surfaceContainerHighest = Color(0xFFE1E5EA),
    outline = Color(0xFF747775),
    outlineVariant = Color(0xFFC4C7C5),
    error = ErrorRed,
)

@Composable
fun SmsCTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = Typography(), content = content)
}
