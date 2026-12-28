package com.nessunafiore.meisplayer.core.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.feature.player.TrackMenu
import com.nessunafiore.meisplayer.model.Track

/** Lista de canciones; tocar una reproduce toda la lista desde ahí. header añade contenido antes de las filas. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackList(
    tracks: List<Track>, modifier: Modifier = Modifier, playlistId: Long? = null, numbered: Boolean = false,
    header: (LazyListScope.() -> Unit)? = null, footer: (LazyListScope.() -> Unit)? = null,
) {
    val g = LocalGraph.current
    val ui by g.player.ui.collectAsState()
    val favorites by g.library.favorites.collectAsState()
    var menu by remember { mutableStateOf<Track?>(null) }
    LazyColumn(modifier, contentPadding = PaddingValues(bottom = 16.dp)) {
        header?.invoke(this)
        itemsIndexed(tracks, key = { i, t -> "$i:${t.id}" }) { i, t ->
            TrackRow(t, onClick = { g.player.playTracks(tracks, i) }, onMore = { menu = t }, current = ui.current?.id == t.id, modifier = Modifier.animateItemPlacement(), favorite = t.id in favorites, onFavorite = { g.library.toggleFavorite(t) }, number = if (numbered) i + 1 else null)
        }
        footer?.invoke(this)
    }
    menu?.let { TrackMenu(it, { menu = null }, playlistId = playlistId) }
}
