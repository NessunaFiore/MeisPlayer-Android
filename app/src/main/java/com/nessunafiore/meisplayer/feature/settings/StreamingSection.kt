package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Caché de streaming (límite 2 GB) y letras en internet. */
@Composable
fun StreamingSection() {
    val g = LocalGraph.current
    val s by g.settings.state.collectAsState()
    var used by remember { mutableLongStateOf(0L) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { used = withContext(Dispatchers.IO) { g.audioCache.usedBytes } }
    SurfaceCard {
        Text(stringResource(R.string.settings_streaming), style = MaterialTheme.typography.titleLarge, color = Meis.palette.text)
        ToggleRow(stringResource(R.string.settings_youtube), s.youtube) { v -> g.settings.update { it.copy(youtube = v) } }
        Text(stringResource(R.string.settings_youtubeHint), color = Meis.palette.textMuted)
        Text(stringResource(R.string.settings_audioCache), color = Meis.palette.textMuted)
        Text(stringResource(R.string.settings_cacheUsed, used / (1024 * 1024)), color = Meis.palette.text)
        PillButton(stringResource(R.string.settings_clearCache), { scope.launch(Dispatchers.IO) { g.audioCache.clear(); used = g.audioCache.usedBytes } })
        ToggleRow(stringResource(R.string.settings_lyricsOnline), s.lyricsOnline) { v -> g.settings.update { it.copy(lyricsOnline = v) } }
    }
}
