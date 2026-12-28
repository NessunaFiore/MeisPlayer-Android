package com.nessunafiore.meisplayer.feature.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.ErrorState
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.SectionTitle
import com.nessunafiore.meisplayer.core.ui.TrackRow
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.data.library.filterQuery
import com.nessunafiore.meisplayer.feature.library.libraryViewModel
import com.nessunafiore.meisplayer.feature.player.TrackMenu
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.source.SourceId

/** Búsqueda: tu biblioteca al instante; YouTube Music y Audius tras una breve pausa al escribir. */
@Composable
fun SearchScreen(nav: NavState) {
    val player = playerViewModel()
    val library = libraryViewModel()
    val favorites by player.favorites.collectAsState()
    val songs by library.songs.collectAsState()
    val ui by player.ui.collectAsState()
    val vm = graphViewModel { SearchViewModel(catalog) }
    val results by vm.results.collectAsState()
    val lists by vm.lists.collectAsState()
    var menu by remember { mutableStateOf<Track?>(null) }
    val focus = remember { FocusRequester() }
    val query = nav.searchQuery
    // Al volver de un artista o una lista, el teclado taparía los resultados.
    LaunchedEffect(Unit) { if (nav.searchQuery.isBlank()) runCatching { focus.requestFocus() } }
    LaunchedEffect(query) { vm.search(query) }
    val local = remember(songs, query) { if (query.isBlank()) emptyList() else songs.filterQuery(query).take(8) }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            query, { nav.searchQuery = it }, Modifier.fillMaxWidth().padding(horizontal = Space.s4).focusRequester(focus), singleLine = true,
            placeholder = { Text(stringResource(R.string.topbar_search)) }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
        )
        LazyColumn(Modifier.fillMaxSize()) {
            if (query.isNotBlank()) item(key = "found") { FoundRows(lists, nav) }
            if (local.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.search_local)) }
                itemsIndexed(local, key = { _, t -> "l:" + t.id }) { i, t -> TrackRow(t, { player.playTracks(local, i) }, { menu = t }, current = ui.current?.id == t.id, favorite = t.id in favorites, onFavorite = { player.toggleFavorite(t) }) }
            }
            if (results.isEmpty() && local.isEmpty()) item { EmptyState(stringResource(R.string.search_title), stringResource(R.string.search_hint), Modifier.fillMaxWidth().padding(Space.s6)) }
            val row: @Composable (List<Track>, Int) -> Unit = { list, i ->
                TrackRow(list[i], { player.playTracks(list, i) }, { menu = list[i] }, current = ui.current?.id == list[i].id, favorite = list[i].id in favorites, onFavorite = { player.toggleFavorite(list[i]) })
            }
            results.forEach { (source, state) -> results(source.name, titleOf(source), state, { vm.search(query, force = true) }, row) }
        }
    }
    menu?.let { TrackMenu(it, { menu = null }) }
}

/** Resultados de una fuente, con su propio estado: que una falle no tapa a la otra. */
private fun LazyListScope.results(key: String, title: Int, state: Load<List<Track>>, onRetry: () -> Unit, row: @Composable (List<Track>, Int) -> Unit) {
    item(key = "$key:title") { SectionTitle(stringResource(title)) }
    when (state) {
        Load.Loading -> item(key = "$key:load") { LoadingState(Modifier.fillMaxWidth().padding(Space.s6)) }
        Load.Failed -> item(key = "$key:fail") { ErrorState(onRetry, Modifier.fillMaxWidth().padding(Space.s4)) }
        is Load.Done -> {
            if (state.data.isEmpty()) item(key = "$key:none") { EmptyState(stringResource(R.string.search_noResults), modifier = Modifier.fillMaxWidth().padding(Space.s4)) }
            itemsIndexed(state.data, key = { i, t -> "$key:$i:${t.id}" }) { i, _ -> row(state.data, i) }
        }
    }
}

private fun titleOf(source: SourceId) = when (source) {
    SourceId.AUDIUS -> R.string.search_audius
    SourceId.YOUTUBE -> R.string.search_songs
}
