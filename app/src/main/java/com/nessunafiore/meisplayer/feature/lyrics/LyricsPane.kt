package com.nessunafiore.meisplayer.feature.lyrics

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.lyrics.Lrc
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.launch

/** Letra sincronizada: línea activa resaltada, desplazamiento automático, toque para saltar y ajuste de sincronía. */
@Composable
fun LyricsPane(track: Track?, showToolbar: Boolean, modifier: Modifier = Modifier.fillMaxSize(), textColor: Color = Meis.palette.text) {
    val player = playerViewModel()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    if (track == null) { EmptyState(stringResource(R.string.lyrics_nothing), modifier = modifier); return }

    val vm = graphViewModel { LyricsViewModel(lyrics) }
    val shown by vm.state.collectAsState()
    // Al cambiar de canción, el estado anterior no se dibuja.
    val state = if (shown.trackId == track.id) shown else LyricsState()
    val offset = state.offsetMs
    var size by remember { mutableIntStateOf(22) }
    LaunchedEffect(track.id) { vm.open(track) }

    val pos by player.position.collectAsState()
    val l = state.lyrics
    // La posición cambia varias veces por segundo; la letra solo se redibuja al cambiar de línea.
    val active by remember(l, offset) { derivedStateOf { if (l != null) Lrc.activeIndex(l, pos, offset) else -1 } }
    val listState = rememberLazyListState()
    LaunchedEffect(active) { if (active >= 0) listState.animateScrollToItem((active - 2).coerceAtLeast(0)) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() }.getOrNull()
            if (text != null) vm.import(track, text)
        }
    }

    Column(modifier) {
        if (showToolbar) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.s2), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                IconBtn(Icons.Rounded.FastRewind, stringResource(R.string.lyrics_earlier), { vm.shift(track, -100) }, tint = textColor)
                Text(stringResource(R.string.lyrics_syncOffset, offset), color = Meis.palette.textMuted, modifier = Modifier.padding(horizontal = Space.s2))
                IconBtn(Icons.Rounded.FastForward, stringResource(R.string.lyrics_later), { vm.shift(track, 100) }, tint = textColor)
                IconBtn(Icons.Rounded.TextDecrease, stringResource(R.string.lyrics_smaller), { size = (size - 2).coerceAtLeast(14) }, tint = textColor)
                IconBtn(Icons.Rounded.TextIncrease, stringResource(R.string.lyrics_larger), { size = (size + 2).coerceAtMost(34) }, tint = textColor)
                IconBtn(Icons.Rounded.Language, stringResource(R.string.lyrics_search), { vm.searchOnline(track) }, tint = textColor)
                IconBtn(Icons.Rounded.FolderOpen, stringResource(R.string.lyrics_open), { picker.launch(arrayOf("*/*")) }, tint = textColor)
            }
        }
        when {
            state.loading -> LoadingState()
            l == null || l.lines.isEmpty() -> EmptyState(stringResource(R.string.lyrics_notFound), stringResource(R.string.lyrics_none))
            else -> LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Space.s5, vertical = Space.s8)) {
                itemsIndexed(l.lines) { i, line ->
                    val on = i == active || !l.synced
                    Text(
                        line.text.ifBlank { "..." }, fontSize = size.sp, fontWeight = if (i == active) FontWeight.Bold else FontWeight.Medium,
                        color = if (on) textColor else textColor.copy(alpha = 0.45f), textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().clickable(enabled = l.synced) { player.seekTo((line.timeMs - l.offsetMs - offset).coerceAtLeast(0)) }.padding(vertical = Space.s2),
                    )
                }
            }
        }
    }
}
