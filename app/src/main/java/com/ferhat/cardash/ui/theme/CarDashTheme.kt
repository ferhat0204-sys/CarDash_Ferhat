package com.ferhat.cardash.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object DashColors {
    val Background = Color(0xFF0B1316)
    val BackgroundCenter = Color(0xFF2B434B)
    val Surface = Color(0xFF131B1F)
    val SurfaceElevated = Color(0xFF1E2A30)
    val Border = Color(0xFF2A3B42)
    val Primary = Color(0xFFFFD000)
    val Navy = Color(0xFF0B2265)
    val NavyText = Color(0xFF0A1E5A)
    val InnerDisc = Color(0xFF4A6068)
    val AccentOrange = Color(0xFFE84D2B)
    val Success = Color(0xFF22C55E)
    val Warning = Color(0xFFF5B041)
    val Danger = Color(0xFFE85A3C)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF9EB0B8)
    val SpotifyGreen = Color(0xFF1DB954)
    val YouTubeRed = Color(0xFFFF0033)
}

private val DashColorScheme = darkColorScheme(
    primary = DashColors.Primary,
    secondary = DashColors.Success,
    background = DashColors.Background,
    surface = DashColors.Surface,
    surfaceVariant = DashColors.SurfaceElevated,
    onPrimary = Color(0xFF04131D),
    onBackground = DashColors.TextPrimary,
    onSurface = DashColors.TextPrimary,
    onSurfaceVariant = DashColors.TextSecondary,
    error = DashColors.Danger
)

@Composable
fun CarDashTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DashColorScheme,
        content = content
    )
}
