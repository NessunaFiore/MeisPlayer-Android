package com.nessunafiore.meisplayer.feature.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.artists.of
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.ErrorState
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.PullRefresh
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.feature.account.accountViewModel
import com.nessunafiore.meisplayer.feature.library.ListMenu
import com.nessunafiore.meisplayer.feature.library.ListSource
import com.nessunafiore.meisplayer.feature.library.listActions
import com.nessunafiore.meisplayer.feature.player.PlayerViewModel
import com.nessunafiore.meisplayer.feature.player.TrackMenu
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.Card

/**
 * Explorar, con la misma distribución que en PC: tus artistas y el inicio de YouTube Music tal
 * cual. Sin cuenta, antes va lo último que oíste.
 */
@Composable
fun ExploreScreen(nav: NavState) {
    val player = playerViewModel()
    val accounts = accountViewModel()
    val vm = graphViewModel { ExploreViewModel(library, taste, explore, artistPhotos, settings) }
    val songs by vm.songs.collectAsState()
    val settings by vm.settings.collectAsState()
    val taste by vm.taste.collectAsState()
    val artists by vm.artists.collectAsState()
    val feed by vm.feed.collectAsState()
    val account by accounts.state.collectAsState()
    var menu by remember { mutableStateOf<Track?>(null) }
    var listMenu by remember { mutableStateOf<ListSource?>(null) }
    val lists = listActions()
    LaunchedEffect(settings.language, account.connected, account.profile?.id) { vm.load() }
    val photos by vm.photos.collectAsState()
    LaunchedEffect(artists) { vm.loadPhotos(artists.map { it.artist }) }
    val favorites = stringResource(R.string.playlists_favorites)
    val play: (List<Track>, Int) -> Unit = { list, i -> player.playTracks(list, i) }

    PullRefresh({ vm.reload() }) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Space.s6)) {
        item {
            LazyRow(Modifier.padding(vertical = Space.s2), contentPadding = PaddingValues(horizontal = Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                item { PillButton(stringResource(R.string.library_shuffle), { player.playTracks(songs, shuffle = true) }, icon = Icons.Rounded.Shuffle, primary = true, enabled = songs.isNotEmpty()) }
                item { PillButton(favorites, { nav.push(Route.PlaylistDetail(1L, favorites)) }, icon = Icons.Rounded.Favorite) }
            }
        }
        if (artists.isNotEmpty()) item(key = "artists") {
            SectionHeader(stringResource(R.string.explore_topArtists))
            Carousel { items(artists, key = { it.artist }) { t -> val photo = photos.of(t.artist) ?: t.coverUrl; ArtistView(t.artist, photo) { nav.push(Route.Artist(t.artist, photo)) } } }
        }
        // El inicio de la cuenta ya trae su «Escuchar de nuevo».
        if (taste.recent.isNotEmpty() && (!account.connected || (feed.empty && !feed.loading))) item(key = "recent") {
            SectionHeader(stringResource(R.string.explore_listenAgain))
            Carousel { items(taste.recent, key = { it.id }) { t -> CardView(t.title, t.artist, t.coverUrl, onLong = { menu = t }) { play(taste.recent, taste.recent.indexOf(t)) } } }
        }
        items(feed.youtube, contentType = { "shelf" }) { shelf ->
            SectionHeader(shelf.title)
            Carousel { items(shelf.cards, contentType = { "card" }) { c -> 
                val source = c.listSource()
                CardView(
                    c.title, c.subtitle, c.cover, onPlay = source?.let { { lists.play(it) } },
                    onLong = c.track?.let { t -> { menu = t } } ?: source?.let { { listMenu = it } },
                ) { open(c, nav, player) }
            } }
        }
        if (feed.empty) {
            if (feed.loading) items(3) { CarouselSkeleton() } else item {
                Text(stringResource(R.string.explore_offline), color = Meis.palette.textMuted, modifier = Modifier.padding(Space.s4))
                ErrorState(vm::retry, Modifier.fillMaxWidth().padding(Space.s4))
            }
        }
    } }
    menu?.let { TrackMenu(it, { menu = null }) }
    listMenu?.let { ListMenu(it) { listMenu = null } }
}

private fun Card.listSource() = if (track != null) null else browseId?.let { ListSource.Remote(it, title) }

private fun open(c: Card, nav: NavState, player: PlayerViewModel) {
    c.track?.let { player.playNow(it); return }
    c.browseId?.let { nav.push(Route.Collection(it, c.title)) }
}
