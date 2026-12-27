package com.nessunafiore.meisplayer.feature.explore

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.nessunafiore.meisplayer.feature.library.ListActions
import com.nessunafiore.meisplayer.feature.library.ListMenu
import com.nessunafiore.meisplayer.feature.library.ListSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.ErrorState
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.TrackList
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.feature.settings.FlowChips
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route

private val DiscSize = 120.dp

/** Álbum, lista o artista de YouTube Music: reproducir, aleatorio, poner en cola, descargar o importar. Un artista solo se reproduce, y muestra además sus discos. */
@Composable
fun CollectionScreen(browseId: String, title: String, nav: NavState, inLibrary: Boolean = false) {
    val g = LocalGraph.current
    val context = LocalContext.current.applicationContext
    val actions = remember { ListActions(g, context) }
    var menu by remember { mutableStateOf<ListSource?>(null) }
    val vm = graphViewModel { CollectionViewModel(catalog) }
    val pages by vm.pages.collectAsState()
    val state = pages[browseId] ?: Load.Loading
    LaunchedEffect(browseId) { vm.open(browseId, title) }
    val c = (state as? Load.Done)?.data
    Column(Modifier.fillMaxSize()) {
        PageTitle(c?.title?.ifBlank { title } ?: title)
        when {
            state == Load.Loading -> LoadingState()
            c == null || (c.tracks.isEmpty() && c.shelves.isEmpty()) -> ErrorState({ vm.open(browseId, title) })
            else -> {
                val source = ListSource.Remote(browseId, c.title.ifBlank { title })
                Box(Modifier.padding(horizontal = Space.s4)) { FlowChips {
                    PillButton(stringResource(R.string.explore_playAll), { g.player.playTracks(c.tracks) }, icon = Icons.Rounded.PlayArrow, primary = true)
                    PillButton(stringResource(R.string.library_shuffle), { g.player.playTracks(c.tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle)
                    // La página de un artista se queda simple: eso se hace en cada disco o canción.
                    if (!source.isArtist) {
                        PillButton(stringResource(R.string.menu_addToQueue), { actions.enqueue(c.tracks) }, icon = Icons.Rounded.QueueMusic)
                        PillButton(stringResource(R.string.menu_download), { actions.download(c.tracks, source) }, icon = Icons.Rounded.Download)
                        if (!inLibrary) PillButton(stringResource(R.string.playlists_import), { actions.import(c.tracks, source) }, icon = Icons.Rounded.PlaylistAdd)
                    }
                } }
                TrackList(c.tracks, Modifier.fillMaxSize(), header = {
                    if (c.shelves.isNotEmpty()) item { SectionHeader(stringResource(R.string.explore_topSongs)) }
                }, footer = {
                    items(c.shelves) { shelf ->
                        SectionHeader(shelf.title)
                        Carousel {
                            items(shelf.cards) { d ->
                                val disc = ListSource.Remote(d.browseId.orEmpty(), d.title)
                                CardView(d.title, d.subtitle, d.cover, DiscSize, onLong = { menu = disc }) { nav.push(Route.Collection(disc.browseId, disc.title)) }
                            }
                        }
                    }
                })
            }
        }
    }
    menu?.let { ListMenu(it) { menu = null } }
}
