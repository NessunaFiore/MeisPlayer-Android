package com.nessunafiore.meisplayer.feature.library

import com.nessunafiore.meisplayer.feature.pins.pinOf
import com.nessunafiore.meisplayer.feature.pins.PinButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.ConfirmDialog
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.NameDialog
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.data.db.MeisDb
import com.nessunafiore.meisplayer.feature.explore.Hero
import com.nessunafiore.meisplayer.feature.player.TrackList
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.settings.FlowChips
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.model.Track

@Composable
fun PlaylistDetailScreen(id: Long, name: String, nav: NavState) {
    val player = playerViewModel()
    val library = libraryViewModel()
    val lists by library.playlists.collectAsState()
    var tracks by remember(id) { mutableStateOf<List<Track>>(emptyList()) }
    val actions = listActions()
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val current = lists.firstOrNull { it.id == id }
    LaunchedEffect(lists) { tracks = library.tracksOf(id) }
    val isFav = id == MeisDb.FAVORITES_ID
    val isAlbum = current?.isAlbum == true
    val removeLabel = stringResource(if (isAlbum) R.string.menu_removeFromLibrary else R.string.playlists_delete)
    val displayTitle = current?.takeIf { !it.isFavorites }?.name ?: name
    val cover = current?.cover ?: tracks.firstOrNull()?.coverUrl
    if (tracks.isEmpty()) {
        Column(Modifier.fillMaxSize()) {
            Hero(displayTitle, cover, round = false)
            Box(Modifier.padding(horizontal = Space.s4, vertical = Space.s2)) { FlowChips {
                if (!isFav) {
                    if (!isAlbum) IconBtn(Icons.Rounded.Edit, stringResource(R.string.playlists_rename), { renaming = true })
                    IconBtn(Icons.Rounded.Delete, removeLabel, { deleting = true })
                }
            } }
            EmptyState(stringResource(R.string.state_emptyTitle))
        }
    } else {
        TrackList(tracks, Modifier.fillMaxSize(), playlistId = id, header = {
            item { Hero(displayTitle, cover, round = false) }
            item {
                Box(Modifier.padding(horizontal = Space.s4, vertical = Space.s2)) { FlowChips {
                    PillButton(stringResource(R.string.player_play), { player.playTracks(tracks) }, icon = Icons.Rounded.PlayArrow, primary = true)
                    PillButton(stringResource(R.string.library_shuffle), { player.playTracks(tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle)
                    PillButton(stringResource(R.string.menu_addToQueue), { actions.enqueue(tracks) }, icon = Icons.Rounded.QueueMusic)
                    PillButton(stringResource(R.string.menu_download), { actions.download(tracks) }, icon = Icons.Rounded.Download, enabled = tracks.any { it.isStream })
                    PinButton(pinOf(ListSource.Saved(id, displayTitle), current))
                    if (!isFav) {
                        if (!isAlbum) IconBtn(Icons.Rounded.Edit, stringResource(R.string.playlists_rename), { renaming = true })
                        IconBtn(Icons.Rounded.Delete, removeLabel, { deleting = true })
                    }
                } }
            }
        })
    }
    if (renaming) NameDialog(stringResource(R.string.playlists_rename), displayTitle, { library.renameList(id, it); renaming = false }, { renaming = false })
    if (deleting) ConfirmDialog(removeLabel, { library.deleteList(id); nav.pop() }, { deleting = false })
}
