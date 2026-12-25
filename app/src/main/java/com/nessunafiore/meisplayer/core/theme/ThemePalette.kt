package com.nessunafiore.meisplayer.core.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp

/** Paleta semántica: mismos nombres que los tokens de color del escritorio (src/styles/tokens/color.css). */
data class ThemePalette(
    val id: String,
    val isLight: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val sidebar: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val accentHover: Color,
    val onAccent: Color,
    val border: Color,
    val hover: Color,
    val selected: Color,
    val onSelected: Color,
    val track: Color,
    val danger: Color = Color(0xFFF06483),
    val success: Color = Color(0xFF4CAF78),
)

private fun c(hex: Long) = Color(0xFF000000 or hex)

object Palettes {
    val Rosa = ThemePalette(
        "rosa", false, c(0x120913), c(0x1B0D1D), c(0x2A1027), c(0x1B0B1C), c(0xF8EAF4), c(0xBDA9BB),
        c(0xF044A8), c(0xFF68BC), c(0x21091B), c(0x3B1A34), c(0x35172F), c(0x571445), c(0xFFFFFF), c(0x4A1C40),
    )
    val Light = ThemePalette(
        "light", true, c(0xFBF6F9), c(0xFFFFFF), c(0xF4E7EF), c(0xF5E9F1), c(0x2A1426), c(0x6D5468),
        c(0xB8226F), c(0x971A5A), c(0xFFFFFF), c(0xE8D5E1), c(0xF2E1EC), c(0xEFD0E2), c(0x2A1426), c(0xE4CFDC),
        danger = c(0xC93B4B), success = c(0x2D7A4D),
    )
    val Amoled = Rosa.copy(
        id = "amoled", bg = c(0x000000), surface = c(0x0A070A), surfaceRaised = c(0x150E14), sidebar = c(0x000000),
        border = c(0x241A22), hover = c(0x170F16), selected = c(0x33122A), track = c(0x2A1D27),
    )
    val Cafe = ThemePalette(
        "cafe", false, c(0x472D23), c(0x52352A), c(0x6B433B), c(0x492C22), c(0xF4CBBB), c(0xD89591),
        c(0xE19094), c(0xEEAEB1), c(0x4A2A22), c(0x765044), c(0x754C40), c(0x9D6161), c(0xFFF4EB), c(0x5D392E),
        danger = c(0xFF9A94),
    )
    val Blancos = ThemePalette(
        "blancos", true, c(0xF4F5F7), c(0xFFFFFF), c(0xE9ECF2), c(0xEAEDF2), c(0x18191D), c(0x5B606B),
        c(0x2E333D), c(0x434A57), c(0xFFFFFF), c(0xDFE3EB), c(0xE6E8EE), c(0xD7DCE6), c(0x18191D), c(0xD8DCE4),
        danger = c(0xC93B4B), success = c(0x2D7A4D),
    )

    val presets = listOf(Rosa, Light, Amoled, Cafe, Blancos)
    fun byId(id: String): ThemePalette? = presets.firstOrNull { it.id == id }

    const val DEFAULT_PRIMARY = 0xF044A8
    const val DEFAULT_SECONDARY = 0x16111B

    /** Equivalente de buildCustomPalette de src/styles/palette.ts. */
    fun custom(primary: Color, secondary: Color): ThemePalette {
        val light = secondary.luminance() > 0.42f
        val toward = if (light) Color.Black else Color.White
        val text = if (light) Color(0xFF1A1A1F) else Color(0xFFF4F2F7)
        val selected = lerp(secondary, primary, if (light) 0.22f else 0.34f)
        return ThemePalette(
            id = "custom", isLight = light, bg = secondary,
            surface = lerp(secondary, Color.White, if (light) 0.45f else 0.06f),
            surfaceRaised = lerp(secondary, toward, 0.1f),
            sidebar = lerp(secondary, toward, 0.04f),
            text = text, textMuted = lerp(text, secondary, 0.3f),
            accent = primary, accentHover = lerp(primary, toward, 0.16f), onAccent = textOn(primary),
            border = lerp(secondary, toward, 0.16f),
            hover = lerp(secondary, primary, if (light) 0.14f else 0.2f),
            selected = selected, onSelected = textOn(selected), track = lerp(secondary, toward, 0.14f),
            danger = if (light) c(0xC93B4B) else c(0xF06483),
        )
    }

    fun textOn(bg: Color): Color {
        fun contrast(a: Color, b: Color): Float {
            val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
            return (hi + 0.05f) / (lo + 0.05f)
        }
        val dark = Color(0xFF16161A)
        return if (contrast(bg, Color.White) >= contrast(bg, dark)) Color.White else dark
    }
}
