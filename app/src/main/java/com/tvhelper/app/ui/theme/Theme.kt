package com.tvhelper.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object TvColors {
    val Background = Color(0xFF060913)
    val Surface = Color(0xFF0F1629)
    val SurfaceElevated = Color(0xFF18223C)
    val Glass = Color(0xE00A1022)
    val GlassLight = Color(0xC4141E38)
    val AccentCyan = Color(0xFF00E5FF)
    val LiveRed = Color(0xFFFF2E54)
    val Gold = Color(0xFFFFC107)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val BorderSubtle = Color(0x22FFFFFF)
}

data class LauncherThemeOption(
    val id: String,
    val label: String,
    val colors: List<Color>,
    val accent: Color
)

object LauncherThemes {
    val all = listOf(
        LauncherThemeOption(
            id = "aurora",
            label = "Gece Aurora",
            colors = listOf(Color(0xFF0B142C), Color(0xFF070C1A), Color(0xFF05070E)),
            accent = Color(0xFF00E5FF)
        ),
        LauncherThemeOption(
            id = "oled",
            label = "Saf OLED Siyah",
            colors = listOf(Color(0xFF000000), Color(0xFF000000)),
            accent = Color(0xFF00E5FF)
        ),
        LauncherThemeOption(
            id = "ocean",
            label = "Derin Okyanus",
            colors = listOf(Color(0xFF071D2E), Color(0xFF05121E), Color(0xFF030A12)),
            accent = Color(0xFF38BDF8)
        ),
        LauncherThemeOption(
            id = "graphite",
            label = "Koyu Grafit",
            colors = listOf(Color(0xFF181A20), Color(0xFF101217), Color(0xFF0A0B0E)),
            accent = Color(0xFFE2E8F0)
        ),
        LauncherThemeOption(
            id = "crimson",
            label = "Kızıl Sinema",
            colors = listOf(Color(0xFF240914), Color(0xFF12060D), Color(0xFF080408)),
            accent = Color(0xFFFF2E54)
        )
    )

    fun byId(id: String): LauncherThemeOption = all.firstOrNull { it.id == id } ?: all.first()

    fun backgroundBrush(id: String): Brush = Brush.verticalGradient(byId(id).colors)
}

fun channelBrandColor(channelId: String, category: String): Color {
    return when {
        channelId.startsWith("trt") -> Color(0xFFD32F2F)
        channelId == "atv" || channelId == "ahaber" || channelId == "aspor" -> Color(0xFFE65100)
        channelId == "kanald" -> Color(0xFF1565C0)
        channelId == "showtv" -> Color(0xFFC62828)
        channelId == "startv" -> Color(0xFF6A1B9A)
        channelId == "nowtv" -> Color(0xFFD84315)
        channelId == "tv8" -> Color(0xFF00838F)
        channelId == "ntv" -> Color(0xFF1E3A8A)
        channelId == "haberturk" -> Color(0xFFB71C1C)
        channelId == "cnnturk" -> Color(0xFFC62828)
        channelId == "bloomberght" -> Color(0xFF283593)
        category == "Spor" -> Color(0xFF00695C)
        category == "Belgesel" -> Color(0xFF2E7D32)
        category == "Çocuk" -> Color(0xFFAD1457)
        category == "Haber" -> Color(0xFF37474F)
        else -> Color(0xFF1E293B)
    }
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
