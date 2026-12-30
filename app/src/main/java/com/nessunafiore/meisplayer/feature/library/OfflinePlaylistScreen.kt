package com.nessunafiore.meisplayer.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.feature.player.TrackList
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.settings.FlowChips
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class OfflinePlaylistViewModel(private val loadTracks: () -> List<Track>) : ViewModel() {
    private val _tracks = MutableStateFlow<List<Track>>(emptyList())
    val tracks: StateFlow<List<Track>> = _tracks.asStateFlow()

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) { _tracks.value = loadTracks() }
    }
}

/** Lista dinámica con las canciones cacheadas al 100 % para escuchar sin conexión. */
@Composable
fun OfflinePlaylistScreen() {
    val vm = graphViewModel { OfflinePlaylistViewModel(::offlineCachedTracks) }
    val player = playerViewModel()
    val actions = listActions()
    val tracks by vm.tracks.collectAsState()
    LaunchedEffect(Unit) { vm.refresh() }
    Column(Modifier.fillMaxSize()) {
        PageTitle(stringResource(R.string.playlists_offline))
        Text(
            stringResource(R.string.playlists_offlineHint),
            style = MaterialTheme.typography.bodySmall,
            color = Meis.palette.textMuted,
            modifier = Modifier.padding(horizontal = Space.s4, vertical = Space.s1),
        )
        Box(Modifier.padding(horizontal = Space.s4, vertical = Space.s2)) {
            FlowChips {
                PillButton(stringResource(R.string.player_play), { player.playTracks(tracks) }, icon = Icons.Rounded.PlayArrow, primary = true, enabled = tracks.isNotEmpty())
                PillButton(stringResource(R.string.library_shuffle), { player.playTracks(tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle, enabled = tracks.isNotEmpty())
                PillButton(stringResource(R.string.menu_addToQueue), { actions.enqueue(tracks) }, icon = Icons.AutoMirrored.Rounded.QueueMusic, enabled = tracks.isNotEmpty())
            }
        }
        if (tracks.isEmpty()) EmptyState(stringResource(R.string.playlists_offlineEmpty))
        else TrackList(tracks, Modifier.fillMaxSize())
    }
}
