package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard

/** Caché de streaming (límite 2 GB) y letras en internet. */
@Composable
fun StreamingSection() {
    val prefs = settingsViewModel()
    val s by prefs.state.collectAsState()
    val cache = cacheViewModel()
    val used by cache.used.collectAsState()
    LaunchedEffect(Unit) { cache.measure() }
    SurfaceCard {
        Text(stringResource(R.string.settings_streaming), style = MaterialTheme.typography.titleLarge, color = Meis.palette.text)
        Text(stringResource(R.string.settings_audioCache), color = Meis.palette.textMuted)
        Text(stringResource(R.string.settings_cacheUsed, used / (1024 * 1024)), color = Meis.palette.text)
        PillButton(stringResource(R.string.settings_clearCache), { cache.clear() })
        ToggleRow(stringResource(R.string.settings_lyricsOnline), s.lyricsOnline) { v -> prefs.update { it.copy(lyricsOnline = v) } }
    }
}
