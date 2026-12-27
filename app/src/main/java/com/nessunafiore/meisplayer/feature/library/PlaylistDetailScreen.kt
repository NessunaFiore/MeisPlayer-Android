package com.nessunafiore.meisplayer.feature.library

import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.QueueMusic
import com.nessunafiore.meisplayer.feature.settings.FlowChips
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.ConfirmDialog
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.NameDialog
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.TrackList
import com.nessunafiore.meisplayer.data.db.MeisDb
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.model.Track

@Composable
fun PlaylistDetailScreen(id: Long, name: String, nav: NavState) {
    val g = LocalGraph.current
    val lists by g.library.playlists.collectAsState()
    var tracks by remember(id) { mutableStateOf<List<Track>>(emptyList()) }
    val context = LocalContext.current.applicationContext
    val actions = remember { ListActions(g, context) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val current = lists.firstOrNull { it.id == id }
    LaunchedEffect(lists) { tracks = g.library.tracksOf(id) }
    val isFav = id == MeisDb.FAVORITES_ID
    Column(Modifier.fillMaxSize()) {
        PageTitle(current?.takeIf { !it.isFavorites }?.name ?: name)
        Box(Modifier.padding(horizontal = Space.s4)) { FlowChips {
            PillButton(stringResource(R.string.player_play), { g.player.playTracks(tracks) }, icon = Icons.Rounded.PlayArrow, primary = true, enabled = tracks.isNotEmpty())
            PillButton(stringResource(R.string.library_shuffle), { g.player.playTracks(tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle, enabled = tracks.isNotEmpty())
            PillButton(stringResource(R.string.menu_addToQueue), { actions.enqueue(tracks) }, icon = Icons.Rounded.QueueMusic, enabled = tracks.isNotEmpty())
            PillButton(stringResource(R.string.menu_download), { actions.download(tracks) }, icon = Icons.Rounded.Download, enabled = tracks.any { it.isStream })
            if (!isFav) {
                IconBtn(Icons.Rounded.Edit, stringResource(R.string.playlists_rename), { renaming = true })
                IconBtn(Icons.Rounded.Delete, stringResource(R.string.playlists_delete), { deleting = true })
            }
        } }
        if (tracks.isEmpty()) EmptyState(stringResource(R.string.state_emptyTitle)) else TrackList(tracks, Modifier.fillMaxSize(), playlistId = id)
    }
    if (renaming) NameDialog(stringResource(R.string.playlists_rename), name, { g.library.renameList(id, it); renaming = false }, { renaming = false })
    if (deleting) ConfirmDialog(stringResource(R.string.playlists_delete), { g.library.deleteList(id); nav.pop() }, { deleting = false })
}
