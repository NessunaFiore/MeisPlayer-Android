package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Palettes
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.theme.ThemePalette
import com.nessunafiore.meisplayer.core.ui.Chip
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.SurfaceCard

private fun themeLabel(id: String) = when (id) {
    "rosa" -> R.string.theme_rosa; "light" -> R.string.theme_light; "amoled" -> R.string.theme_amoled
    "cafe" -> R.string.theme_cafe; "blancos" -> R.string.theme_blancos; else -> R.string.theme_custom
}

/** Muestra del tema: su fondo real y su acento, partidos en diagonal. Así no se confunden dos temas con el mismo acento. */
@Composable
private fun ThemeSwatch(theme: ThemePalette) {
    Canvas(Modifier.size(24.dp).clip(CircleShape).border(1.5.dp, Meis.palette.textMuted.copy(alpha = 0.6f), CircleShape)) {
        drawRect(theme.bg)
        drawPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, theme.accent)
    }
}

/** Los mismos temas del escritorio (sin Vinilo) y el tema personalizado con dos colores. */
@Composable
fun ThemeSection() {
    val g = LocalGraph.current
    val s by g.settings.state.collectAsState()
    /** 0: ninguno, 1: principal, 2: fondo. */
    var picking by remember { mutableIntStateOf(0) }
    SurfaceCard {
        Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.titleLarge, color = Meis.palette.text)
        FlowChips {
            for (id in Palettes.presets.map { it.id } + "custom") {
                val pal = Palettes.byId(id) ?: Palettes.custom(Color(0xFF000000.toInt() or s.customPrimary), Color(0xFF000000.toInt() or s.customSecondary))
                Chip(stringResource(themeLabel(id)), s.themeId == id, { g.settings.update { it.copy(themeId = id) } }, leading = {
                    ThemeSwatch(pal)
                })
            }
        }
        if (s.themeId == "custom") {
            ColorRow(stringResource(R.string.settings_primary), s.customPrimary) { picking = 1 }
            ColorRow(stringResource(R.string.settings_secondary), s.customSecondary) { picking = 2 }
        }
    }
    if (picking != 0) {
        val main = picking == 1
        ColorPickerDialog(
            stringResource(if (main) R.string.settings_primary else R.string.settings_secondary), if (main) s.customPrimary else s.customSecondary,
            onPick = { c -> g.settings.update { if (main) it.copy(customPrimary = c) else it.copy(customSecondary = c) } }, onDismiss = { picking = 0 },
        )
    }
}

/** Nombre del color y su muestra; al tocarla se abre el selector. */
@Composable
private fun ColorRow(label: String, rgb: Int, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(Radius.md).clickable(onClick = onClick).padding(vertical = Space.s2), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Meis.palette.text, modifier = Modifier.weight(1f))
        Box(Modifier.size(56.dp, 32.dp).clip(Radius.md).background(Color(0xFF000000.toInt() or rgb)).border(1.5.dp, Meis.palette.textMuted.copy(alpha = 0.6f), Radius.md))
    }
}
