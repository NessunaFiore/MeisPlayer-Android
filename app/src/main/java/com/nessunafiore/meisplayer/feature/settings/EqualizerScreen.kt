package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Chip
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import com.nessunafiore.meisplayer.player.EqualizerPresets
import java.util.Locale

private fun presetLabel(id: String) = when (id) {
    "flat" -> R.string.eq_preset_flat; "bass" -> R.string.eq_preset_bass; "treble" -> R.string.eq_preset_treble
    "vocal" -> R.string.eq_preset_vocal; "rock" -> R.string.eq_preset_rock; "pop" -> R.string.eq_preset_pop
    "jazz" -> R.string.eq_preset_jazz; "classical" -> R.string.eq_preset_classical; "electronic" -> R.string.eq_preset_electronic
    else -> R.string.eq_preset_custom
}

private fun hzLabel(hz: Int) = if (hz >= 1000) String.format(Locale.ROOT, "%.1f kHz", hz / 1000f).replace(".0", "") else "$hz Hz"

/** Ecualizador: interruptor, preajustes, graves, agudos y una banda por cada frecuencia que ofrece el dispositivo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerScreen() {
    val g = LocalGraph.current
    val eq by g.equalizer.state.collectAsState()
    val p = Meis.palette
    val colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.track)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = Space.s6)) {
        PageTitle(stringResource(R.string.settings_equalizer))
        Column(Modifier.padding(horizontal = Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            SurfaceCard {
                ToggleRow(stringResource(R.string.eq_on), eq.enabled) { g.equalizer.setEnabled(it) }
                if (!eq.available) Text(stringResource(R.string.eq_unavailable), color = p.textMuted)
            }
            SurfaceCard {
                Text(stringResource(R.string.eq_presets), style = MaterialTheme.typography.titleLarge, color = p.text)
                FlowChips {
                    for (pr in EqualizerPresets.all) Chip(stringResource(presetLabel(pr.id)), eq.presetId == pr.id, { g.equalizer.setPreset(pr.id) })
                    if (eq.presetId == "custom") Chip(stringResource(R.string.eq_preset_custom), true, {})
                }
                PillButton(stringResource(R.string.eq_reset), { g.equalizer.reset() })
            }
            SurfaceCard {
                Text(stringResource(R.string.eq_bass), color = p.text)
                Slider(eq.bass.toFloat(), { g.equalizer.setBass(it.toInt()) }, valueRange = 0f..100f, colors = colors, enabled = eq.available)
                Text(stringResource(R.string.eq_treble), color = p.text)
                Slider(eq.treble.toFloat(), { g.equalizer.setTreble(it.toInt()) }, valueRange = -100f..100f, colors = colors, enabled = eq.available)
            }
            if (eq.bandHz.isNotEmpty()) SurfaceCard {
                Text(stringResource(R.string.eq_bands), style = MaterialTheme.typography.titleLarge, color = p.text)
                eq.bandHz.forEachIndexed { i, hz ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(hzLabel(hz), color = p.textMuted, modifier = Modifier.width(72.dp), style = MaterialTheme.typography.bodySmall)
                        Slider(
                            eq.bandLevels[i].toFloat(), { g.equalizer.setBand(i, it.toInt()) }, Modifier.weight(1f),
                            valueRange = eq.minLevel.toFloat()..eq.maxLevel.toFloat(), colors = colors,
                        )
                        Text(String.format(Locale.ROOT, "%+.0f dB", eq.bandLevels[i] / 100f), color = p.textMuted, modifier = Modifier.width(52.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
