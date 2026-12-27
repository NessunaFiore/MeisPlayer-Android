package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.i18n.Language
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Chip
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route

@Composable
fun SettingsScreen(nav: NavState, onLanguageChanged: () -> Unit) {
    val g = LocalGraph.current
    val s by g.settings.state.collectAsState()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = Space.s6)) {
        PageTitle(stringResource(R.string.nav_settings))
        Column(Modifier.padding(horizontal = Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            ThemeSection()

            SurfaceCard {
                Text(stringResource(R.string.settings_language), style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = Meis.palette.text)
                FlowChips {
                    for (l in Language.entries) Chip(l.nativeName, (s.language ?: Language.ES) == l, {
                        g.settings.update { it.copy(language = l) }; onLanguageChanged()
                    })
                }
            }

            AccountSection(nav)
            com.nessunafiore.meisplayer.feature.link.LinkSection()

            SurfaceCard {
                Text(stringResource(R.string.settings_playback), style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = Meis.palette.text)
                PillButton(stringResource(R.string.settings_equalizerOpen), { nav.push(Route.Equalizer) }, icon = Icons.Rounded.Equalizer, primary = true)
                ToggleRow(stringResource(R.string.settings_autoplay), s.autoplay) { v -> g.settings.update { it.copy(autoplay = v) } }
                Text(stringResource(R.string.settings_autoplayHint), color = Meis.palette.textMuted)
                ToggleRow(stringResource(R.string.settings_tintPlayer), s.tintPlayer) { v -> g.settings.update { it.copy(tintPlayer = v) } }
            }

            SpotifySection(nav)
            HistorySection()
            StreamingSection()

            com.nessunafiore.meisplayer.feature.about.UpdateCard()
            SurfaceCard {
                PillButton(stringResource(R.string.nav_about), { nav.push(Route.About) }, icon = Icons.Rounded.Info)
            }
        }
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = Meis.palette
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = p.text, modifier = Modifier.weight(1f))
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent, uncheckedTrackColor = p.track, uncheckedBorderColor = p.border))
    }
}

/** Fila de chips que salta de línea. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FlowChips(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalArrangement = Arrangement.spacedBy(Space.s2),
    ) { content() }
}
