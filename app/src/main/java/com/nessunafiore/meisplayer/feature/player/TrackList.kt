package com.nessunafiore.meisplayer.feature.player

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.core.ui.TrackRow
import com.nessunafiore.meisplayer.model.Track

/** Lista de canciones; tocar una reproduce toda la lista desde ahí, o [queue] si aquí solo se ve una parte. header añade contenido antes de las filas. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackList(
    tracks: List<Track>, modifier: Modifier = Modifier, playlistId: Long? = null, numbered: Boolean = false,
    state: LazyListState = rememberLazyListState(), queue: List<Track> = tracks,
    header: (LazyListScope.() -> Unit)? = null, footer: (LazyListScope.() -> Unit)? = null,
) {
    val player = playerViewModel()
    val ui by player.ui.collectAsState()
    val favorites by player.favorites.collectAsState()
    var menu by remember { mutableStateOf<Track?>(null) }
    LazyColumn(modifier, state, contentPadding = PaddingValues(bottom = 16.dp)) {
        header?.invoke(this)
        itemsIndexed(tracks, key = { i, t -> "$i:${t.id}" }) { i, t ->
            TrackRow(t, onClick = { if (queue === tracks) player.playTracks(tracks, i) else player.playTracks(queue, queue.indexOf(t)) }, onMore = { menu = t }, current = ui.current?.id == t.id, modifier = Modifier.animateItemPlacement(), favorite = t.id in favorites, onFavorite = { player.toggleFavorite(t) }, number = if (numbered) i + 1 else null)
        }
        footer?.invoke(this)
    }
    menu?.let { TrackMenu(it, { menu = null }, playlistId = playlistId) }
}
