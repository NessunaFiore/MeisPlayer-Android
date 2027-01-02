package com.nessunafiore.meisplayer.feature.search

import com.nessunafiore.meisplayer.core.ui.skeleton
import com.nessunafiore.meisplayer.core.ui.TrackRowSkeleton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.ErrorState
import com.nessunafiore.meisplayer.core.ui.SectionTitle
import com.nessunafiore.meisplayer.core.ui.TrackRow
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.data.library.filterQuery
import com.nessunafiore.meisplayer.feature.library.libraryViewModel
import com.nessunafiore.meisplayer.feature.player.TrackMenu
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.source.SourceId

/** Búsqueda: tu biblioteca al instante; YouTube Music y Audius tras una breve pausa al escribir. El campo es [SearchBar]. */
@Composable
fun SearchScreen(nav: NavState) {
    val player = playerViewModel()
    val library = libraryViewModel()
    val favorites by player.favorites.collectAsState()
    val songs by library.songs.collectAsState()
    val ui by player.ui.collectAsState()
    val vm = searchViewModel()
    val results by vm.results.collectAsState()
    val lists by vm.lists.collectAsState()
    val history by vm.history.collectAsState()
    var menu by remember { mutableStateOf<Track?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val query = nav.searchQuery
    LaunchedEffect(query) { vm.search(query) }
    val local = remember(songs, query) { if (query.isBlank()) emptyList() else songs.filterQuery(query).take(8) }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (query.isBlank() && history.isNotEmpty()) {
                item(key = "history_head") {
                    Row(
                        Modifier.fillMaxWidth().padding(start = Space.s4, end = Space.s2, top = Space.s2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.search_recent),
                            style = MaterialTheme.typography.titleSmall,
                            color = Meis.palette.textMuted,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { vm.clearHistory() }) {
                            Text(stringResource(R.string.search_clear))
                        }
                    }
                }
                items(history, key = { "h:$it" }) { item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                nav.searchQuery = item
                                vm.rememberQuery(item)
                                vm.search(item, now = true)
                                keyboard?.hide()
                            }
                            .padding(start = Space.s4, end = Space.s2, top = Space.s2, bottom = Space.s2),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.s3),
                    ) {
                        Icon(Icons.Rounded.History, null, tint = Meis.palette.textMuted, modifier = Modifier.size(18.dp))
                        Text(item, color = Meis.palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IconButton(onClick = { vm.removeHistory(item) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.common_close), tint = Meis.palette.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            if (query.isNotBlank()) item(key = "found") { FoundRows(lists, nav) }
            if (local.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.search_local)) }
                itemsIndexed(local, key = { _, t -> "l:" + t.id }) { i, t ->
                    TrackRow(
                        t,
                        { vm.rememberQuery(query); player.playTracks(local, i) },
                        { menu = t },
                        current = ui.current?.id == t.id,
                        favorite = t.id in favorites,
                        onFavorite = { player.toggleFavorite(t) },
                    )
                }
            }
            if (query.isBlank() && history.isEmpty()) {
                item { EmptyState(stringResource(R.string.search_title), stringResource(R.string.search_hint), Modifier.fillMaxWidth().padding(Space.s6)) }
            }
            val row: @Composable (List<Track>, Int) -> Unit = { list, i ->
                TrackRow(
                    list[i],
                    { vm.rememberQuery(query); player.playTracks(list, i) },
                    { menu = list[i] },
                    current = ui.current?.id == list[i].id,
                    favorite = list[i].id in favorites,
                    onFavorite = { player.toggleFavorite(list[i]) },
                )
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
        Load.Loading -> item(key = "$key:load") { Column(Modifier.skeleton()) { repeat(SKELETON_ROWS) { TrackRowSkeleton(it) } } }
        Load.Failed -> item(key = "$key:fail") { ErrorState(onRetry, Modifier.fillMaxWidth().padding(Space.s4)) }
        is Load.Done -> {
            if (state.data.isEmpty()) item(key = "$key:none") { EmptyState(stringResource(R.string.search_noResults), modifier = Modifier.fillMaxWidth().padding(Space.s4)) }
            itemsIndexed(state.data, key = { i, t -> "$key:$i:${t.id}" }) { i, _ -> row(state.data, i) }
        }
    }
}

private const val SKELETON_ROWS = 6

private fun titleOf(source: SourceId) = when (source) {
    SourceId.AUDIUS -> R.string.search_audius
    SourceId.YOUTUBE -> R.string.search_songs
}
