package com.tvhelper.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object TvColors {
    val Background = Color(0xFF060913)
    val Surface = Color(0xFF0E1528)
    val SurfaceElevated = Color(0xFF16203A)
    val Glass = Color(0xD90A1022)
    val GlassLight = Color(0xB8141E38)
    val AccentCyan = Color(0xFF00E5FF)
    val LiveRed = Color(0xFFFF2E54)
    val Gold = Color(0xFFFFC107)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val BorderSubtle = Color(0x26FFFFFF)
}

private val DarkScheme = darkColorScheme(
    primary = TvColors.AccentCyan,
    secondary = TvColors.LiveRed,
    background = TvColors.Background,
    surface = TvColors.Surface,
    onPrimary = Color(0xFF03111C),
    onSecondary = Color.White,
    onBackground = TvColors.TextPrimary,
    onSurface = TvColors.TextPrimary
)

@Composable
fun TvProTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        content = content
    )
}
