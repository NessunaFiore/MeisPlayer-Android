package com.nessunafiore.meisplayer.feature.explore

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.ErrorState
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.TrackList
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.feature.settings.FlowChips
import kotlinx.coroutines.launch

/** Álbum o lista de YouTube Music: reproducir, aleatorio, descargar todo. */
@Composable
fun CollectionScreen(browseId: String, title: String) {
    val g = LocalGraph.current
    val toast = LocalToast.current
    val vm = graphViewModel { CollectionViewModel(catalog) }
    val state by vm.state.collectAsState()
    LaunchedEffect(browseId) { vm.open(browseId, title) }
    val added = stringResource(R.string.toast_downloadAdded)
    val imported = stringResource(R.string.toast_imported)
    val c = (state as? Load.Done)?.data
    Column(Modifier.fillMaxSize()) {
        PageTitle(c?.title?.ifBlank { title } ?: title)
        when {
            state == Load.Loading -> LoadingState()
            c == null || c.tracks.isEmpty() -> ErrorState({ vm.open(browseId, title) })
            else -> {
                Box(Modifier.padding(horizontal = Space.s4)) { FlowChips {
                    PillButton(stringResource(R.string.explore_playAll), { g.player.playTracks(c.tracks) }, icon = Icons.Rounded.PlayArrow, primary = true)
                    PillButton(stringResource(R.string.library_shuffle), { g.player.playTracks(c.tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle)
                    PillButton(stringResource(R.string.menu_download), { g.downloads.add(c.tracks.filter { it.downloadable }); toast(added) }, icon = Icons.Rounded.Download)
                    PillButton(stringResource(R.string.playlists_import), { g.scope.launch { g.library.importList(c.title.ifBlank { title }, c.tracks); toast(imported) } }, icon = Icons.Rounded.PlaylistAdd)
                } }
                TrackList(c.tracks, Modifier.fillMaxSize())
            }
        }
    }
}
