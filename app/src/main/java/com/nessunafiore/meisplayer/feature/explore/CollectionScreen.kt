package com.nessunafiore.meisplayer.feature.explore

import com.nessunafiore.meisplayer.feature.pins.pinOf
import com.nessunafiore.meisplayer.feature.pins.PinButton
import com.nessunafiore.meisplayer.feature.library.savedCopy
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.artists.sameImage
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.ErrorState
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.feature.library.ListSource
import com.nessunafiore.meisplayer.feature.library.listActions
import com.nessunafiore.meisplayer.feature.player.TrackList
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.settings.FlowChips
import com.nessunafiore.meisplayer.feature.shell.NavState

/** Álbum, lista o artista de YouTube Music: reproducir, aleatorio, poner en cola, descargar o importar. Un artista tiene su propia página, [ArtistPage]: [photo] es la que se muestra y [official], la de YouTube Music. */
@Composable
fun CollectionScreen(browseId: String, title: String, nav: NavState, inLibrary: Boolean = false, photo: String? = null, official: String? = photo) {
    val player = playerViewModel()
    val actions = listActions()
    val vm = graphViewModel { CollectionViewModel(catalog) }
    val pages by vm.pages.collectAsState()
    val state = pages[browseId] ?: Load.Loading
    LaunchedEffect(browseId) { vm.open(browseId, title) }
    val c = (state as? Load.Done)?.data
    val source = ListSource.Remote(browseId, c?.title.orEmpty().ifBlank { title }, c?.cover ?: c?.tracks?.firstOrNull()?.coverUrl ?: photo, c?.subtitle.orEmpty())
    if (source.isArtist && c != null && (c.tracks.isNotEmpty() || c.shelves.isNotEmpty())) { ArtistPage(browseId, c, source.title, photo, c.about.banner?.takeUnless { sameImage(it, official) }, nav); return }
    val saved = savedCopy(source)
    val displayTitle = c?.title?.ifBlank { title } ?: title
    when {
        state == Load.Loading -> Column(Modifier.fillMaxSize()) { PageTitle(displayTitle); LoadingState() }
        c == null || c.tracks.isEmpty() -> Column(Modifier.fillMaxSize()) { PageTitle(displayTitle); ErrorState({ vm.open(browseId, title) }) }
        else -> {
            TrackList(c.tracks, Modifier.fillMaxSize(), header = {
                item { Hero(displayTitle, c.cover ?: c.tracks.firstOrNull()?.coverUrl, round = false) }
                item {
                    Box(Modifier.padding(horizontal = Space.s4, vertical = Space.s2)) { FlowChips {
                        PillButton(stringResource(R.string.explore_playAll), { player.playTracks(c.tracks) }, icon = Icons.Rounded.PlayArrow, primary = true)
                        PillButton(stringResource(R.string.library_shuffle), { player.playTracks(c.tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle)
                        PillButton(stringResource(R.string.menu_addToQueue), { actions.enqueue(c.tracks) }, icon = Icons.Rounded.QueueMusic)
                        PillButton(stringResource(R.string.menu_download), { actions.download(c.tracks, source) }, icon = Icons.Rounded.Download)
                        if (source.isAlbum) PillButton(
                            stringResource(if (saved != null) R.string.menu_favoriteRemove else R.string.menu_favoriteAdd),
                            { if (saved != null) actions.forget(saved.id) else actions.import(c.tracks, source) },
                            icon = if (saved != null) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        )
                        else if (!inLibrary) PillButton(stringResource(R.string.playlists_import), { actions.import(c.tracks, source) }, icon = Icons.Rounded.PlaylistAdd)
                        PinButton(pinOf(source))
                    } }
                }
            })
        }
    }
}
