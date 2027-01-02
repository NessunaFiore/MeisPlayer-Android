package com.nessunafiore.meisplayer.feature.library

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.SectionTitle
import com.nessunafiore.meisplayer.core.ui.TrackRow
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.data.library.LibraryHits
import com.nessunafiore.meisplayer.data.library.matcher
import com.nessunafiore.meisplayer.feature.player.TrackMenu
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Found(val query: String, val hits: LibraryHits, val account: List<LibraryEntry>)

/** Busca solo en la biblioteca: canciones, álbumes, artistas y playlists. El campo está en el encabezado. */
@Composable
fun LibrarySearchScreen(nav: NavState) {
    val library = libraryViewModel()
    val accountLists = playlistsViewModel()
    val player = playerViewModel()
    val entries = rememberLibraryEntries(nav)
    val query = libraryState().query
    val content by library.content.collectAsState()
    val lists by library.playlists.collectAsState()
    val account by accountLists.account.collectAsState()
    val remote by accountLists.remote.collectAsState()
    val ui by player.ui.collectAsState()
    val favorites by player.favorites.collectAsState()
    var songMenu by remember { mutableStateOf<Track?>(null) }
    var listMenu by remember { mutableStateOf<ListSource?>(null) }
    LaunchedEffect(account.connected, account.profile?.id) { accountLists.loadRemote() }

    val favoritesName = stringResource(R.string.playlists_favorites)
    // Se busca fuera del hilo de la interfaz; mientras, sigue lo anterior.
    val found by produceState<Found?>(null, query, content, lists, remote, entries) {
        value = withContext(Dispatchers.Default) {
            val fits = matcher(query)
            val cards = (remote as? Load.Done)?.data.orEmpty().filter { account.connected && query.isNotBlank() && fits(it.title) }
            Found(query, content.search(query, lists), cards.mapIndexed { i, card -> entries.of(card, i) })
        }
    }
    val now = found
    if (query.isBlank()) { EmptyState(stringResource(R.string.library_search), stringResource(R.string.library_searchHint)); return }
    if (now == null || !content.ready) { LoadingState(); return }
    val hits = now.hits
    val fits = remember(query) { matcher(query) }
    val auto = listOf(AutoList.LOCAL, AutoList.YOUTUBE, AutoList.OFFLINE).filter { fits(stringResource(it.label)) }.map { kind ->
        LibraryEntry("auto:$kind", stringResource(kind.label), stringResource(R.string.library_auto), null, null) { nav.push(Route.Auto(kind)) }
    }
    val favoritesEntry = lists.firstOrNull { it.isFavorites }?.takeIf { fits(favoritesName) }?.let { entries.of(it.copy(name = favoritesName)) }
    val playlists = auto + listOfNotNull(favoritesEntry) + hits.playlists.map(entries::of) + now.account
    val albums = hits.savedAlbums.map(entries::of) + hits.albums.map { entries.of(GroupKind.ALBUM, it) }
    val artists = hits.artists.map { entries.of(GroupKind.ARTIST, it) }
    if (playlists.isEmpty() && albums.isEmpty() && artists.isEmpty() && hits.songs.isEmpty()) {
        if (now.query == query) EmptyState(stringResource(R.string.search_noResults))
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        val menu: (ListSource) -> Unit = { listMenu = it }
        section(R.string.library_artists, artists, menu)
        section(R.string.library_albums, albums, menu)
        section(R.string.library_playlists, playlists, menu)
        if (hits.songs.isNotEmpty()) item("title:songs") { SectionTitle(stringResource(R.string.library_songs)) }
        itemsIndexed(hits.songs, key = { _, t -> t.id }, contentType = { _, _ -> "song" }) { i, t ->
            TrackRow(t, { player.playTracks(hits.songs, i) }, { songMenu = t }, current = ui.current?.id == t.id, favorite = t.id in favorites, onFavorite = { player.toggleFavorite(t) })
        }
    }
    songMenu?.let { TrackMenu(it, { songMenu = null }) }
    listMenu?.let { ListMenu(it, inLibrary = true) { listMenu = null } }
}

private fun LazyListScope.section(title: Int, found: List<LibraryEntry>, onMenu: (ListSource) -> Unit) {
    if (found.isEmpty()) return
    item("title:$title") { SectionTitle(stringResource(title)) }
    items(found, key = { it.key }, contentType = { "row" }) { EntryRow(it, Modifier.padding(horizontal = Space.s3), onMenu) }
}
