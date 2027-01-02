package com.nessunafiore.meisplayer.feature.library

import com.nessunafiore.meisplayer.data.library.Group
import com.nessunafiore.meisplayer.feature.shell.NavState
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import com.nessunafiore.meisplayer.feature.pins.pinOf
import com.nessunafiore.meisplayer.feature.pins.PinButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.artists.of
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.data.library.LibraryContent
import com.nessunafiore.meisplayer.feature.explore.Hero
import com.nessunafiore.meisplayer.feature.player.TrackList
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.settings.FlowChips

enum class GroupKind { ALBUM, ARTIST, FOLDER }

fun LibraryContent.groups(kind: GroupKind) = when (kind) { GroupKind.ALBUM -> albums; GroupKind.ARTIST -> artists; GroupKind.FOLDER -> folders }

/** Un álbum, artista o carpeta de la biblioteca con sus canciones. */
@Composable
fun GroupScreen(kind: GroupKind, key: String, nav: NavState) {
    val player = playerViewModel()
    val library = libraryViewModel()
    val photos by library.photos.collectAsState()
    val content by library.content.collectAsState()
    var editing by remember(key) { mutableStateOf(false) }
    val group = remember(content, kind, key) { content.groups(kind).firstOrNull { it.key == key } }
    if (kind != GroupKind.ARTIST) {
        // Mientras se lee la biblioteca, o si ya no está, aún no hay nombre que enseñar.
        val shown = group ?: Group(key, "", "", null, emptyList())
        val source = remember(kind, shown) { ListSource.Grouped(kind, shown) }
        DetailPage(
            source, shown.title, if (kind == GroupKind.FOLDER) stringResource(R.string.library_device) else shown.subtitle, shown.cover,
            if (group == null && !content.ready) null else shown.tracks, nav, if (kind == GroupKind.FOLDER) Icons.Rounded.Folder else Icons.Rounded.MusicNote,
        ) { EmptyState(stringResource(R.string.state_emptyTitle), modifier = Modifier) }
        return
    }
    if (group == null) { if (content.ready) EmptyState(stringResource(R.string.state_emptyTitle)) else LoadingState(); return }
    val cover = photos.of(group.title) ?: group.cover
    TrackList(group.tracks, Modifier.fillMaxSize(), header = {
        item { Hero(group.title, cover) }
        item {
            Box(Modifier.padding(horizontal = Space.s4, vertical = Space.s2)) { FlowChips {
                PillButton(stringResource(R.string.player_play), { player.playTracks(group.tracks) }, icon = Icons.Rounded.PlayArrow, primary = true)
                PillButton(stringResource(R.string.library_shuffle), { player.playTracks(group.tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle)
                PinButton(pinOf(ListSource.Grouped(kind, group)))
                PillButton(stringResource(R.string.artist_changePhoto), { editing = true }, icon = Icons.Rounded.PhotoCamera)
            } }
        }
    })
    if (editing) ArtistPhotoDialog(group.title) { editing = false }
}
