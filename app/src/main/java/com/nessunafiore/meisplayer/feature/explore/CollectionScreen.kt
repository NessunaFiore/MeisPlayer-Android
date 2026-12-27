package com.nessunafiore.meisplayer.feature.explore

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.nessunafiore.meisplayer.feature.library.ListActions
import com.nessunafiore.meisplayer.feature.library.ListSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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

/** Álbum, lista o artista de YouTube Music: reproducir, aleatorio, poner en cola y descargar todo. Un artista muestra además sus discos. */
@Composable
fun CollectionScreen(browseId: String, title: String, nav: NavState) {
    val g = LocalGraph.current
    val context = LocalContext.current.applicationContext
    val actions = remember { ListActions(g, context) }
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
                Box(Modifier.padding(horizontal = Space.s4)) { FlowChips {
                    PillButton(stringResource(R.string.explore_playAll), { g.player.playTracks(c.tracks) }, icon = Icons.Rounded.PlayArrow, primary = true)
                    PillButton(stringResource(R.string.library_shuffle), { g.player.playTracks(c.tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle)
                    PillButton(stringResource(R.string.menu_addToQueue), { actions.enqueue(c.tracks) }, icon = Icons.Rounded.QueueMusic)
                    PillButton(stringResource(R.string.menu_download), { actions.download(c.tracks, ListSource.Remote(browseId, c.title.ifBlank { title })) }, icon = Icons.Rounded.Download)
                } }
                TrackList(c.tracks, Modifier.fillMaxSize(), header = {
                    if (c.shelves.isNotEmpty()) item { SectionHeader(stringResource(R.string.explore_topSongs)) }
                }, footer = {
                    items(c.shelves) { shelf ->
                        SectionHeader(shelf.title)
                        Carousel { items(shelf.cards) { d -> CardView(d.title, d.subtitle, d.cover, DiscSize) { nav.push(Route.Collection(d.browseId.orEmpty(), d.title)) } } }
                    }
                })
            }
        }
    }
}
