package com.nessunafiore.meisplayer.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LocalPalette = staticCompositionLocalOf { Palettes.Rosa }

object Meis {
    val palette: ThemePalette
        @Composable @ReadOnlyComposable get() = LocalPalette.current
}

// Solo la tipografía del sistema: no hay fuente Minecraft en Android.
private fun ts(size: Int, weight: FontWeight, line: Int) =
    TextStyle(fontFamily = FontFamily.Default, fontSize = size.sp, fontWeight = weight, lineHeight = line.sp)

private val MeisTypography = Typography(
    headlineLarge = ts(34, FontWeight.Bold, 40),
    headlineMedium = ts(24, FontWeight.Bold, 30),
    titleLarge = ts(18, FontWeight.Bold, 24),
    titleMedium = ts(15, FontWeight.SemiBold, 20),
    bodyLarge = ts(14, FontWeight.Normal, 20),
    bodyMedium = ts(13, FontWeight.Normal, 18),
    bodySmall = ts(12, FontWeight.Normal, 16),
    labelLarge = ts(14, FontWeight.SemiBold, 20),
    labelMedium = ts(12, FontWeight.SemiBold, 16),
)

@Composable
fun MeisTheme(palette: ThemePalette, content: @Composable () -> Unit) {
    val scheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent, onPrimary = palette.onAccent, background = palette.bg, onBackground = palette.text,
            surface = palette.surface, onSurface = palette.text, surfaceVariant = palette.surfaceRaised,
            onSurfaceVariant = palette.textMuted, outline = palette.border, error = palette.danger,
            secondaryContainer = palette.selected, onSecondaryContainer = palette.onSelected,
        )
    } else {
        darkColorScheme(
            primary = palette.accent, onPrimary = palette.onAccent, background = palette.bg, onBackground = palette.text,
            surface = palette.surface, onSurface = palette.text, surfaceVariant = palette.surfaceRaised,
            onSurfaceVariant = palette.textMuted, outline = palette.border, error = palette.danger,
            secondaryContainer = palette.selected, onSecondaryContainer = palette.onSelected,
        )
    }
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = MeisTypography, content = content)
    }
}
