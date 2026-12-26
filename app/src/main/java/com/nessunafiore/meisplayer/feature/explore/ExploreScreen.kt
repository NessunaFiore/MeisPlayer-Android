package com.nessunafiore.meisplayer.feature.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.AppGraph
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.artists.of
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.ErrorState
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.PullRefresh
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.feature.player.TrackMenu
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.Card
import com.nessunafiore.meisplayer.streaming.audius.AudiusClient

/**
 * Explorar: primero las recomendaciones de la cuenta de YouTube Music, si hay sesión; luego lo del oyente (historial y
 * gustos, guardados en el teléfono) y las recomendaciones de Audius.
 */
@Composable
fun ExploreScreen(nav: NavState) {
    val g = LocalGraph.current
    val vm = graphViewModel { ExploreViewModel(library, taste, explore, artistPhotos, settings) }
    val songs by vm.songs.collectAsState()
    val settings by vm.settings.collectAsState()
    val taste by vm.taste.collectAsState()
    val feed by vm.feed.collectAsState()
    val ui by g.player.ui.collectAsState()
    var menu by remember { mutableStateOf<Track?>(null) }
    LaunchedEffect(settings.genres, settings.youtube) { vm.onTasteChanged() }
    val photos by vm.photos.collectAsState()
    LaunchedEffect(taste.artists) { vm.loadPhotos(taste.artists.map { it.artist }) }
    val favorites = stringResource(R.string.playlists_favorites)
    val playAll = stringResource(R.string.explore_playAll)
    val added = remember(songs) { songs.sortedByDescending { it.addedAt }.take(20) }
    val account by g.account.state.collectAsState()
    // Con la cuenta iniciada son recomendaciones personales y van primero; sin ella, son generales y van al final.
    val youtube: LazyListScope.() -> Unit = {
        items(feed.youtube) { shelf ->
            SectionHeader(shelf.title)
            Carousel { items(shelf.cards) { c -> CardView(c.title, c.subtitle, c.cover, onLong = c.track?.let { t -> { menu = t } }) { open(c, nav, g) } } }
        }
    }
    val play: (List<Track>, Int) -> Unit = { list, i -> g.player.playTracks(list, i) }

    PullRefresh({ vm.reload() }) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Space.s6)) {
        item {
            LazyRow(Modifier.padding(vertical = Space.s2), contentPadding = PaddingValues(horizontal = Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                item { PillButton(stringResource(R.string.library_shuffle), { g.player.playTracks(songs.ifEmpty { feed.forYou }, shuffle = true) }, icon = Icons.Rounded.Shuffle, primary = true, enabled = songs.isNotEmpty() || feed.forYou.isNotEmpty()) }
                item { PillButton(favorites, { nav.push(Route.PlaylistDetail(1L, favorites)) }, icon = Icons.Rounded.Favorite) }
            }
        }
        if (account.connected) youtube()
        if (taste.recent.isNotEmpty()) item(key = "recent") {
            SectionHeader(stringResource(R.string.explore_listenAgain))
            Carousel { items(taste.recent, key = { it.id }) { t -> CardView(t.title, t.artist, t.coverUrl, onLong = { menu = t }) { play(taste.recent, taste.recent.indexOf(t)) } } }
        }
        if (feed.forYou.isNotEmpty()) item(key = "forYou") {
            SectionHeader(stringResource(R.string.explore_forYou), playAll) { play(feed.forYou, 0) }
            QuickPicks(feed.forYou, ui.current?.id, { play(feed.forYou, it) }, { menu = it })
        }
        item(key = "genres") {
            SectionHeader(stringResource(R.string.explore_yourTaste))
            GenrePicker(settings.genres, vm::toggleGenre)
        }
        // Con pocas escuchas esta fila repetiría "Escuchar de nuevo".
        if (taste.plays > taste.recent.size && taste.frequent.size > 3) item(key = "frequent") {
            SectionHeader(stringResource(R.string.explore_mostPlayed), playAll) { play(taste.frequent, 0) }
            Carousel { items(taste.frequent, key = { it.id }) { t -> CardView(t.title, t.artist, t.coverUrl, onLong = { menu = t }) { play(taste.frequent, taste.frequent.indexOf(t)) } } }
        }
        if (taste.artists.isNotEmpty()) item(key = "artists") {
            SectionHeader(stringResource(R.string.explore_topArtists))
            Carousel { items(taste.artists, key = { it.artist }) { t -> ArtistView(t.artist, photos.of(t.artist) ?: t.coverUrl) { nav.searchQuery = t.artist; nav.push(Route.Search) } } }
        }
        if (added.isNotEmpty()) item(key = "added") {
            SectionHeader(stringResource(R.string.explore_recent))
            Carousel { items(added, key = { it.id }) { t -> CardView(t.title, t.artist, t.coverUrl, onLong = { menu = t }) { play(added, added.indexOf(t)) } } }
        }
        items(feed.genres, key = { "g:" + it.first }) { (genre, tracks) ->
            SectionHeader(stringResource(R.string.explore_trendingIn, genreName(genre)), playAll) { play(tracks, 0) }
            Carousel { items(tracks, key = { it.id }) { t -> CardView(t.title, t.artist, t.coverUrl, onLong = { menu = t }) { play(tracks, tracks.indexOf(t)) } } }
        }
        if (feed.playlists.isNotEmpty()) item(key = "lists") {
            SectionHeader(stringResource(R.string.explore_popularLists))
            Carousel { items(feed.playlists, key = { it.id }) { l -> CardView(l.title, l.author, l.cover) { nav.push(Route.Collection(AudiusClient.PLAYLIST + l.id, l.title)) } } }
        }
        if (!account.connected) youtube()
        if (feed.empty) {
            if (feed.loading) items(3) { CarouselSkeleton() } else item {
                Text(stringResource(R.string.explore_offline), color = Meis.palette.textMuted, modifier = Modifier.padding(Space.s4))
                ErrorState(vm::retry, Modifier.fillMaxWidth().padding(Space.s4))
            }
        }
    } }
    menu?.let { TrackMenu(it, { menu = null }) }
}

private fun open(c: Card, nav: NavState, g: AppGraph) {
    c.track?.let { g.player.playNow(it); return }
    c.browseId?.let { nav.push(Route.Collection(it, c.title)) }
}
