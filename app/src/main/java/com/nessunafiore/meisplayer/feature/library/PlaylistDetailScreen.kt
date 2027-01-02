package com.nessunafiore.meisplayer.feature.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.data.db.MeisDb
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.model.Playlist

/** Una playlist del usuario, Favoritos o un álbum guardado. */
@Composable
fun PlaylistDetailScreen(id: Long, name: String, nav: NavState) {
    val library = libraryViewModel()
    val lists by library.playlists.collectAsState()
    val tracks by remember(id) { library.tracksOf(id) }.collectAsState(library.lastTracks(id))
    val current = lists.firstOrNull { it.id == id }
    val title = current?.takeIf { !it.isFavorites }?.name ?: name
    DetailPage(
        ListSource.Saved(id, title), title, creatorOf(current), current?.cover ?: tracks?.firstOrNull()?.coverUrl, tracks, nav,
        icon = if (id == MeisDb.FAVORITES_ID) Icons.Rounded.Favorite else Icons.Rounded.MusicNote,
    ) { EmptyState(stringResource(R.string.state_emptyTitle), modifier = Modifier) }
}

/** De quién es una lista guardada: el artista de un álbum, de dónde se trajo o el propio usuario. */
@Composable
private fun creatorOf(list: Playlist?): String {
    val source = list?.source
    return when {
        list == null -> ""
        list.isAlbum -> list.artist
        source == null || source.startsWith("wrapped:") -> stringResource(R.string.detail_yours)
        list.isSpotify -> "Spotify"
        source.startsWith("audius:") -> "Audius"
        else -> "YouTube Music"
    }
}
