package com.nessunafiore.meisplayer.feature.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.artists.of
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.ErrorState
import com.nessunafiore.meisplayer.core.ui.PullRefresh
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.db.MeisDb
import com.nessunafiore.meisplayer.data.pins.Pin
import com.nessunafiore.meisplayer.data.pins.PinKind
import com.nessunafiore.meisplayer.feature.account.accountViewModel
import com.nessunafiore.meisplayer.feature.library.AutoList
import com.nessunafiore.meisplayer.feature.library.GroupKind
import com.nessunafiore.meisplayer.feature.library.ListMenu
import com.nessunafiore.meisplayer.feature.library.ListSource
import com.nessunafiore.meisplayer.feature.library.groups
import com.nessunafiore.meisplayer.feature.library.libraryViewModel
import com.nessunafiore.meisplayer.feature.library.listActions
import com.nessunafiore.meisplayer.feature.player.TrackMenu
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.feature.wrapped.WrappedBanner
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.Card
import com.nessunafiore.meisplayer.streaming.InnerTubeParser
import com.nessunafiore.meisplayer.taste.AlbumPick

/** Más pequeñas que las de una página: aquí hay varias filas seguidas. */
private val CardSize = 124.dp
private val ArtistSize = 84.dp

/**
 * Inicio: selección rápida, lo fijado (canciones, álbumes, playlists y artistas) álbumes recomendados, tus artistas, lo
 * último que oíste y las filas de YouTube Music. Solo salen las secciones que tienen algo.
 */
@Composable
fun ExploreScreen(nav: NavState) {
    val player = playerViewModel()
    val accounts = accountViewModel()
    val vm = graphViewModel { ExploreViewModel(library, taste, explore, recommendations, pins, settings, wrapped, ::offlineCachedTracks) }
    val lists = listActions()
    val libraryVm = libraryViewModel()
    val home by vm.home.collectAsState()
    val feed by vm.feed.collectAsState()
    val photos by libraryVm.photos.collectAsState()
    val loading by vm.loading.collectAsState()
    val failed by vm.failed.collectAsState()
    val wrapped by vm.wrapped.collectAsState()
    val settings by vm.settings.collectAsState()
    val offline by vm.offline.collectAsState()
    val account by accounts.state.collectAsState()
    val ui by player.ui.collectAsState()
    var menu by remember { mutableStateOf<Track?>(null) }
    var listMenu by remember { mutableStateOf<ListSource?>(null) }
    LaunchedEffect(settings.language, account.connected, account.profile?.id) { vm.load() }
    LaunchedEffect(failed) { if (failed) vm.refreshOffline() }
    LaunchedEffect(home.artists) { libraryVm.loadPhotos(home.artists.map { it.artist }) }
    val openPin = pinOpener(nav)
    val playList: (ListSource) -> Unit = lists::play

    PullRefresh({ vm.reload() }) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Space.s6)) {
        if (home.quick.isNotEmpty()) item(key = "quick") {
            SectionHeader(stringResource(R.string.home_quick))
            QuickPicks(home.quick, ui.current?.id, onPlay = { player.playTracks(home.quick, it) }, onMore = { menu = it })
        } else if (!home.ready || loading) item(key = "quick_loading") { QuickPicksSkeleton() }

        if (wrapped.showBanner && wrapped.summary != null) item(key = "wrapped_banner") {
            wrapped.summary?.let { s ->
                WrappedBanner(
                    summary = s,
                    onOpen = { nav.nowPlaying = false; nav.wrappedOpen = true },
                    onDismiss = { vm.dismissWrappedBanner(s.period) },
                )
            }
        }

        home.pins[PinKind.SONG]?.let { pins -> item(key = "songs") {
            val songs = pins.mapNotNull { it.track }
            SectionHeader(stringResource(R.string.home_pinnedSongs))
            Carousel { itemsIndexed(songs, key = { _, t -> t.id }) { i, t -> CardView(t.title, t.artist, t.coverUrl, CardSize, CardKind.SONG, onLong = { menu = t }) { player.playTracks(songs, i) } } }
        } }
        for ((kind, title) in PinnedLists) home.pins[kind]?.let { pins -> item(key = "pins:$kind") {
            SectionHeader(stringResource(title))
            Carousel { items(pins, key = { it.ref }) { pin ->
                val shown = openPin(pin)
                if (kind == PinKind.ARTIST) ArtistView(shown.title, shown.cover, ArtistSize, onLong = shown.source?.let { { listMenu = it } }, onClick = shown.open)
                else CardView(
                    shown.title, pin.subtitle, shown.cover, CardSize, if (kind == PinKind.ALBUM) CardKind.ALBUM else CardKind.PLAYLIST,
                    onLong = shown.source?.let { { listMenu = it } }, onPlay = shown.source?.let { { playList(it) } }, onClick = shown.open,
                )
            } }
        } }

        if (home.albums.isNotEmpty()) item(key = "albums") {
            SectionHeader(stringResource(R.string.home_albums))
            Carousel { items(home.albums, contentType = { "album" }) { album ->
                val source = album.source()
                CardView(album.title, album.artist, album.cover, CardSize, CardKind.ALBUM, onLong = { listMenu = source }, onPlay = { playList(source) }) { nav.push(album.route()) }
            } }
        } else if (!home.ready || loading) item(key = "albums_loading") { CarouselSkeleton(CardSize) }

        if (home.artists.isNotEmpty()) item(key = "artists") {
            SectionHeader(stringResource(R.string.explore_topArtists))
            Carousel { items(home.artists, key = { it.artist }) { t ->
                val photo = photos.of(t.artist) ?: t.coverUrl
                ArtistView(t.artist, photo, ArtistSize) { nav.push(Route.Artist(t.artist, photo)) }
            } }
        }
        // El inicio de la cuenta ya trae su «Escuchar de nuevo».
        if (home.recent.isNotEmpty() && (!account.connected || failed)) item(key = "recent") {
            SectionHeader(stringResource(R.string.explore_listenAgain))
            Carousel { itemsIndexed(home.recent, key = { _, t -> t.id }) { i, t -> CardView(t.title, t.artist, t.coverUrl, CardSize, CardKind.SONG, onLong = { menu = t }) { player.playTracks(home.recent, i) } } }
        }
        items(feed.youtube, contentType = { "shelf" }) { shelf ->
            SectionHeader(shelf.title)
            Carousel { items(shelf.cards, contentType = { "card" }) { c ->
                val open: () -> Unit = { c.track?.let(player::playNow) ?: c.browseId?.let { nav.push(Route.Collection(it, c.title)) } }
                val kind = CardKind.of(c)
                if (kind == CardKind.ARTIST) { ArtistView(c.title, c.cover, ArtistSize, onClick = open); return@items }
                val source = c.listSource()
                CardView(
                    c.title, c.subtitle, c.cover, CardSize, kind, onPlay = source?.let { { playList(it) } },
                    onLong = c.track?.let { t -> { menu = t } } ?: source?.let { { listMenu = it } }, onClick = open,
                )
            } }
        }
        if (feed.empty && feed.loading) items(2, contentType = { "shelf_loading" }) { CarouselSkeleton(CardSize) }
        if (failed) item(key = "failed") {
            if (offline.isNotEmpty()) {
                SectionHeader(stringResource(R.string.playlists_offline))
                OfflineExploreCard(tracks = offline, onOpen = { nav.push(Route.Auto(AutoList.OFFLINE)) }, onPlay = { player.playTracks(offline, 0) })
            }
            Text(stringResource(R.string.explore_offline), color = Meis.palette.textMuted, modifier = Modifier.padding(Space.s4))
            ErrorState(vm::retry, Modifier.fillMaxWidth().padding(Space.s4))
        }
    } }
    menu?.let { TrackMenu(it, { menu = null }) }
    listMenu?.let { ListMenu(it) { listMenu = null } }
}

private val PinnedLists = listOf(
    PinKind.ALBUM to R.string.home_pinnedAlbums, PinKind.PLAYLIST to R.string.home_pinnedPlaylists, PinKind.ARTIST to R.string.home_pinnedArtists,
)

/** Lo fijado con sus datos de ahora: una playlist pudo cambiar de nombre o de portada. */
private class PinShown(val title: String, val cover: String?, val source: ListSource?, val open: () -> Unit)

@Composable
private fun pinOpener(nav: NavState): (Pin) -> PinShown {
    val library = libraryViewModel()
    val lists by library.playlists.collectAsState()
    val photos by library.photos.collectAsState()
    val content by library.content.collectAsState()
    val favorites = stringResource(R.string.playlists_favorites)
    return { pin ->
        when {
            pin.ref.startsWith(Pin.LIST) -> {
                val id = pin.ref.removePrefix(Pin.LIST).toLongOrNull() ?: 0
                val list = lists.firstOrNull { it.id == id }
                val name = if (id == MeisDb.FAVORITES_ID) favorites else list?.name ?: pin.title
                PinShown(name, list?.cover, ListSource.Saved(id, name)) { nav.push(Route.PlaylistDetail(id, name)) }
            }
            pin.ref.startsWith(Pin.GROUP) -> {
                val kind = if (pin.kind == PinKind.ARTIST) GroupKind.ARTIST else GroupKind.ALBUM
                val key = pin.ref.removePrefix(Pin.GROUP)
                val group = content.groups(kind).firstOrNull { it.key == key }
                val photo = if (kind == GroupKind.ARTIST) photos.of(pin.title) else null
                PinShown(pin.title, photo ?: group?.cover ?: pin.cover, group?.let { ListSource.Grouped(kind, it) }) { nav.push(Route.LocalGroup(kind, key)) }
            }
            else -> {
                val id = pin.ref.removePrefix(Pin.YOUTUBE)
                PinShown(pin.title, pin.cover, ListSource.Remote(id, pin.title, pin.cover, pin.subtitle)) { nav.push(Route.Collection(id, pin.title, photo = pin.cover)) }
            }
        }
    }
}

private fun Card.listSource() = if (track != null) null else browseId?.let { ListSource.Remote(it, title, cover, InnerTubeParser.withoutKind(subtitle)) }

private fun AlbumPick.source(): ListSource = when (this) {
    is AlbumPick.Online -> ListSource.Remote(browseId, title, cover, artist)
    is AlbumPick.Saved -> ListSource.Saved(list.id, list.name)
    is AlbumPick.Local -> ListSource.Grouped(GroupKind.ALBUM, group)
}

private fun AlbumPick.route(): Route = when (this) {
    is AlbumPick.Online -> Route.Collection(browseId, title)
    is AlbumPick.Saved -> Route.PlaylistDetail(list.id, list.name, album = true)
    is AlbumPick.Local -> Route.LocalGroup(GroupKind.ALBUM, group.key)
}

@Composable
private fun OfflineExploreCard(tracks: List<Track>, onOpen: () -> Unit, onPlay: () -> Unit) {
    val p = Meis.palette
    val covers = tracks.mapNotNull { it.coverUrl }.distinct().take(4)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.s4, vertical = Space.s1)
            .clip(RoundedCornerShape(16.dp))
            .background(p.surfaceRaised)
            .clickable(onClick = onOpen)
            .padding(Space.s3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.s3),
    ) {
        Box(Modifier.size(64.dp)) {
            if (covers.size >= 4) {
                Column(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                        Cover(covers[0], 31.dp, Modifier.weight(1f), RoundedCornerShape(0.dp))
                        Cover(covers[1], 31.dp, Modifier.weight(1f), RoundedCornerShape(0.dp))
                    }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                        Cover(covers[2], 31.dp, Modifier.weight(1f), RoundedCornerShape(0.dp))
                        Cover(covers[3], 31.dp, Modifier.weight(1f), RoundedCornerShape(0.dp))
                    }
                }
            } else {
                Cover(covers.firstOrNull(), 64.dp, shape = RoundedCornerShape(12.dp))
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(p.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.CloudDone, null, tint = p.onAccent, modifier = Modifier.size(12.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.playlists_offline),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = p.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.playlists_count, tracks.size.toString()),
                style = MaterialTheme.typography.bodySmall,
                color = p.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onPlay,
            modifier = Modifier.size(40.dp).clip(CircleShape).background(p.accent),
        ) {
            Icon(Icons.Rounded.PlayArrow, stringResource(R.string.player_play), tint = p.onAccent)
        }
    }
}
