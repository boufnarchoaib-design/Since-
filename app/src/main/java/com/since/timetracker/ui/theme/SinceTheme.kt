package com.since.timetracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.since.timetracker.data.ThemeMode

@Immutable
data class SinceColors(
    val bg: Color,
    val bg2: Color,
    val card: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val accent2: Color,
    val danger: Color,
    val isDark: Boolean
)

val DarkSinceColors = SinceColors(
    bg = Color(0xFF0A0A0C),
    bg2 = Color(0xFF15151A),
    card = Color(0x0EFFFFFF),
    border = Color(0x1AFFFFFF),
    text = Color(0xFFF2F2F5),
    muted = Color(0xFF8C8C98),
    accent = Color(0xFFB9A7FF),
    accent2 = Color(0xFF7FD6FF),
    danger = Color(0xFFFF6B7A),
    isDark = true
)

val LightSinceColors = SinceColors(
    bg = Color(0xFFF4F3F8),
    bg2 = Color(0xFFFFFFFF),
    card = Color(0xB3FFFFFF),
    border = Color(0x17000000),
    text = Color(0xFF17171C),
    muted = Color(0xFF6C6C78),
    accent = Color(0xFF6A4DF0),
    accent2 = Color(0xFF1389C4),
    danger = Color(0xFFD93F52),
    isDark = false
)

val LocalSinceColors = staticCompositionLocalOf { DarkSinceColors }

object SinceTheme {
    val colors: SinceColors
        @Composable get() = LocalSinceColors.current
}

@Composable
fun SinceTheme(
    mode: ThemeMode,
    content: @Composable () -> Unit
) {
    val isDark = when (mode) {
        ThemeMode.AUTO -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val sinceColors = if (isDark) DarkSinceColors else LightSinceColors
    val m3Scheme = if (isDark) {
        darkColorScheme(
            primary = sinceColors.accent,
            secondary = sinceColors.accent2,
            background = sinceColors.bg,
            surface = sinceColors.bg2,
            onPrimary = Color(0xFF0A0A0C),
            onBackground = sinceColors.text,
            onSurface = sinceColors.text,
            error = sinceColors.danger
        )
    } else {
        lightColorScheme(
            primary = sinceColors.accent,
            secondary = sinceColors.accent2,
            background = sinceColors.bg,
            surface = sinceColors.bg2,
            onPrimary = Color.White,
            onBackground = sinceColors.text,
            onSurface = sinceColors.text,
            error = sinceColors.danger
        )
    }

    CompositionLocalProvider(LocalSinceColors provides sinceColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content
        )
    }
}
