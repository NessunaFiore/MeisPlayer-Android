package com.nessunafiore.meisplayer.feature.library

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.data.library.SortMode
import com.nessunafiore.meisplayer.data.library.sortedBy
import com.nessunafiore.meisplayer.feature.player.TrackList
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.settings.FlowChips
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel
import com.nessunafiore.meisplayer.model.Track

/** Playlists que se llenan solas: no se guardan en ningún sitio, así que no hay nada que borrar ni renombrar. */
enum class AutoList(@StringRes val label: Int, @StringRes val hint: Int, val icon: ImageVector) {
    LOCAL(R.string.library_autoLocal, R.string.library_autoLocalHint, Icons.Rounded.PhoneAndroid),
    YOUTUBE(R.string.library_autoYoutube, R.string.library_autoYoutubeHint, Icons.Rounded.SmartDisplay),
    /** Canciones cacheadas al 100 % para escuchar sin conexión. */
    OFFLINE(R.string.playlists_offline, R.string.playlists_offlineHint, Icons.Rounded.CloudDone),
}

@Composable
fun AutoListScreen(kind: AutoList) {
    val library = libraryViewModel()
    val content by library.content.collectAsState()
    when (kind) {
        AutoList.LOCAL -> {
            val access = rememberAudioAccess(library::rescan)
            val scanning by library.scanning.collectAsState()
            Page(kind, content.local, sortable = true) {
                when {
                    !access.granted -> AudioPermissionPanel(access.request)
                    scanning || !content.ready -> LoadingState()
                    else -> EmptyState(stringResource(R.string.state_emptyTitle), stringResource(R.string.library_empty))
                }
            }
        }
        AutoList.YOUTUBE -> Page(kind, content.online, sortable = true) {
            if (content.ready) EmptyState(stringResource(R.string.state_emptyTitle), stringResource(R.string.library_autoYoutubeEmpty)) else LoadingState()
        }
        AutoList.OFFLINE -> {
            val vm = playlistsViewModel()
            val tracks by vm.offline.collectAsState()
            LaunchedEffect(Unit) { vm.loadOffline() }
            Page(kind, tracks) { EmptyState(stringResource(R.string.playlists_offlineEmpty)) }
        }
    }
}

/** [empty] va centrado en el espacio que deja el encabezado. */
@Composable
private fun Page(kind: AutoList, found: List<Track>, sortable: Boolean = false, empty: @Composable () -> Unit) {
    val player = playerViewModel()
    val actions = listActions()
    val settings by settingsViewModel().state.collectAsState()
    var sorting by remember { mutableStateOf(false) }
    val mode = SortMode.fromKey(settings.sort)
    val tracks = remember(found, mode, sortable) { if (sortable) found.sortedBy(mode) else found }
    if (tracks.isEmpty()) Column(Modifier.fillMaxSize()) {
        Header(kind, 0)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { empty() }
    } else TrackList(tracks, Modifier.fillMaxSize(), header = {
        item { Header(kind, tracks.size) }
        item {
            Box(Modifier.padding(horizontal = Space.s4, vertical = Space.s2)) { FlowChips {
                PillButton(stringResource(R.string.player_play), { player.playTracks(tracks) }, icon = Icons.Rounded.PlayArrow, primary = true)
                PillButton(stringResource(R.string.library_shuffle), { player.playTracks(tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle)
                IconBtn(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.menu_addToQueue), { actions.enqueue(tracks) }, size = 44.dp)
                if (sortable) IconBtn(Icons.Rounded.SwapVert, stringResource(R.string.library_sort), { sorting = true }, size = 44.dp)
            } }
        }
    })
    if (sorting) SortSheet { sorting = false }
}

@Composable
private fun Header(kind: AutoList, count: Int) {
    val p = Meis.palette
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s2),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3),
    ) {
        AutoCover(kind.icon, 84.dp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(kind.label), style = MaterialTheme.typography.headlineMedium, color = p.text, maxLines = 1)
            Text("${stringResource(R.string.library_auto)} · ${stringResource(R.string.library_tracks, count)}", style = MaterialTheme.typography.labelMedium, color = p.accent)
            Text(stringResource(kind.hint), style = MaterialTheme.typography.bodySmall, color = p.textMuted)
        }
    }
}
