package com.nessunafiore.meisplayer.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.artists.of
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.data.library.Group
import com.nessunafiore.meisplayer.data.library.groupByAlbum
import com.nessunafiore.meisplayer.data.library.groupByArtist
import com.nessunafiore.meisplayer.data.library.groupByFolder
import com.nessunafiore.meisplayer.feature.player.TrackList
import com.nessunafiore.meisplayer.feature.player.playerViewModel

enum class GroupKind { ALBUM, ARTIST, FOLDER }

/** Álbumes, artistas o carpetas como cuadrícula de portadas; al tocar una se abre su lista de canciones. */
@Composable
fun GroupsTab(kind: GroupKind) {
    val player = playerViewModel()
    val library = libraryViewModel()
    val songs by library.songs.collectAsState()
    var open by remember(kind) { mutableStateOf<Group?>(null) }
    val groups = remember(songs, kind) {
        when (kind) { GroupKind.ALBUM -> songs.groupByAlbum(); GroupKind.ARTIST -> songs.groupByArtist(); GroupKind.FOLDER -> songs.groupByFolder() }
    }
    val photos by library.photos.collectAsState()
    var editing by remember(kind) { mutableStateOf(false) }
    if (kind == GroupKind.ARTIST) LaunchedEffect(groups) { library.loadPhotos(groups.map { it.title }) }
    open?.let { grp ->
        BackHandler { open = null }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(horizontal = Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                PillButton(stringResource(R.string.player_play), { player.playTracks(grp.tracks) }, icon = Icons.Rounded.PlayArrow, primary = true)
                PillButton(stringResource(R.string.library_shuffle), { player.playTracks(grp.tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle)
                PillButton(stringResource(R.string.common_back), { open = null })
            }
            if (kind == GroupKind.ARTIST) Row(Modifier.padding(horizontal = Space.s4, vertical = Space.s3), verticalAlignment = Alignment.CenterVertically) {
                Cover(photos.of(grp.title) ?: grp.cover, 84.dp, shape = Radius.full)
                Column(Modifier.padding(start = Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s2)) {
                    Ellipsis(grp.title, bold = true)
                    PillButton(stringResource(R.string.artist_changePhoto), { editing = true }, icon = Icons.Rounded.PhotoCamera)
                }
            } else Ellipsis(grp.title, Modifier.padding(horizontal = Space.s4, vertical = Space.s2), bold = true)
            if (editing) ArtistPhotoDialog(grp.title) { editing = false }
            TrackList(grp.tracks, Modifier.fillMaxSize())
        }
        return
    }
    if (groups.isEmpty()) { EmptyState(stringResource(R.string.state_emptyTitle)); return }
    LazyVerticalGrid(
        GridCells.Adaptive(140.dp), Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(Space.s4),
        horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalArrangement = Arrangement.spacedBy(Space.s4),
    ) {
        items(groups, key = { it.key }) { grp ->
            val artist = kind == GroupKind.ARTIST
            Column(Modifier.fillMaxWidth().clickable { open = grp }, horizontalAlignment = if (artist) Alignment.CenterHorizontally else Alignment.Start) {
                if (artist) Cover(photos.of(grp.title) ?: grp.cover, 132.dp, shape = Radius.full) else Cover(grp.cover, 140.dp, Modifier.fillMaxWidth(), Radius.md)
                Ellipsis(grp.title, Modifier.padding(top = Space.s2), bold = true)
                Ellipsis(if (kind == GroupKind.ARTIST) stringResource(R.string.library_tracks, grp.tracks.size) else grp.subtitle, color = Meis.palette.textMuted)
            }
        }
    }
}
