package com.futbolito.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class TeamColorOption(
    val name: String,
    val primary: Color,
    val secondary: Color
)

val TeamColorOptions = listOf(
    TeamColorOption("Rojo", Color(0xFFD61F26), Color(0xFFFFFFFF)),
    TeamColorOption("Azul", Color(0xFF0055A5), Color(0xFFFFFFFF)),
    TeamColorOption("Dorado", Color(0xFFEAB308), Color(0xFF0E2A5C)),
    TeamColorOption("Verde", Color(0xFF007A33), Color(0xFFFFFFFF)),
    TeamColorOption("Morado", Color(0xFF7C3AED), Color(0xFFFFFFFF)),
    TeamColorOption("Negro", Color(0xFF1E293B), Color(0xFFF59E0B))
)

@Immutable
data class FutbolitoPalette(
    val isNight: Boolean,
    val background: Color,
    val surfaceCard: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val grassA: Color,
    val grassB: Color,
    val bezelTop: Color,
    val bezelBottom: Color
)

private val DayPalette = FutbolitoPalette(
    isNight = false,
    background = Color(0xFFEEF3F8),
    surfaceCard = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFDBE3EE),
    textPrimary = Color(0xFF1E293B),
    textMuted = Color(0xFF64748B),
    grassA = Color(0xFF7CB838),
    grassB = Color(0xFF85C43D),
    bezelTop = Color(0xFFE2E8F0),
    bezelBottom = Color(0xFFCBD5E1)
)

private val NightPalette = FutbolitoPalette(
    isNight = true,
    background = Color(0xFF0F141E),
    surfaceCard = Color(0xFF192233),
    cardBorder = Color(0xFF29354D),
    textPrimary = Color(0xFFF1F5F9),
    textMuted = Color(0xFF94A3B8),
    grassA = Color(0xFF14532D),
    grassB = Color(0xFF166534),
    bezelTop = Color(0xFF475569),
    bezelBottom = Color(0xFF1E293B)
)

val LocalFutbolitoPalette = staticCompositionLocalOf { DayPalette }

@Composable
fun FutbolitoTheme(
    nightMode: Boolean,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    val palette = if (nightMode) NightPalette else DayPalette
    val scheme = if (nightMode) {
        darkColorScheme(
            primary = accentColor,
            background = palette.background,
            surface = palette.surfaceCard,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        lightColorScheme(
            primary = accentColor,
            background = palette.background,
            surface = palette.surfaceCard,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }

    CompositionLocalProvider(LocalFutbolitoPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

