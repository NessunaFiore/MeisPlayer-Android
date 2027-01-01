package com.nessunafiore.meisplayer.feature.cassette

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.data.library.filterQuery
import com.nessunafiore.meisplayer.feature.skins.PhoneList
import com.nessunafiore.meisplayer.feature.skins.SkinPlayerViewModel
import com.nessunafiore.meisplayer.model.Track

private enum class Shelf(val label: Int) { NOW(R.string.cassette_playing), LIBRARY(R.string.nav_library), LISTS(R.string.library_playlists) }

/** «Mis cintas»: la cola, la biblioteca y las listas, sobre el mismo aluminio. Letra vuelve al aparato y la pone en el altavoz. */
@Composable
fun TapesSection(vm: SkinPlayerViewModel, lyrics: Boolean, onLyrics: () -> Unit, modifier: Modifier = Modifier) {
    var shelf by rememberSaveable { mutableStateOf(Shelf.NOW) }
    Column(modifier.clickable(remember { MutableInteractionSource() }, null) {}.padding(horizontal = 12.dp).imePadding()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            for (s in Shelf.entries) DeckTab(stringResource(s.label), shelf == s, Modifier.weight(1f)) { shelf = s }
            DeckTab(stringResource(R.string.player_lyrics), lyrics, Modifier.weight(1f), onLyrics)
        }
        when (shelf) {
            Shelf.NOW -> QueueShelf(vm)
            Shelf.LIBRARY -> LibraryShelf(vm)
            Shelf.LISTS -> ListsShelf(vm)
        }
    }
}

@Composable
private fun QueueShelf(vm: SkinPlayerViewModel) {
    val ui by vm.ui.collectAsState()
    if (ui.queue.isEmpty()) { Hint(stringResource(R.string.queue_empty)); return }
    // La lista se abre en lo que suena, con lo ya escuchado por encima.
    val list = rememberLazyListState(if (ui.played.isEmpty()) 0 else ui.played.size + 1)
    LazyColumn(Modifier.fillMaxWidth(), list) {
        fun part(title: Int, places: List<Int>, now: Boolean = false) {
            if (places.isEmpty()) return
            item { Heading(stringResource(title)) }
            itemsIndexed(places) { _, at ->
                val track = ui.queue.getOrNull(at) ?: return@itemsIndexed
                TrackRow(track, now, { vm.jumpTo(at) }, if (now) null else RowAction(Icons.Rounded.Close, stringResource(R.string.cassette_remove)) { vm.remove(at) })
            }
        }
        part(R.string.cassette_played, ui.played)
        part(R.string.queue_playing, listOf(ui.index), now = true)
        part(R.string.cassette_next, ui.next)
    }
}

@Composable
private fun LibraryShelf(vm: SkinPlayerViewModel) {
    val ui by vm.ui.collectAsState()
    val songs by vm.songs.collectAsState()
    val albums by vm.albums.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var byAlbum by rememberSaveable { mutableStateOf(false) }
    Search(query) { query = it }
    Row(Modifier.fillMaxWidth()) {
        DeckTab(stringResource(R.string.library_songs), !byAlbum, Modifier.weight(1f)) { byAlbum = false }
        DeckTab(stringResource(R.string.library_albums), byAlbum, Modifier.weight(1f)) { byAlbum = true }
    }
    val found = remember(songs, query) { songs.filterQuery(query) }
    val foundAlbums = remember(albums, found) { found.mapTo(HashSet()) { it.id }.let { ids -> albums.filter { a -> a.tracks.any { it.id in ids } } } }
    if (found.isEmpty()) { Hint(stringResource(if (songs.isEmpty()) R.string.library_empty else R.string.cassette_noMatches)); return }
    LazyColumn(Modifier.fillMaxWidth()) {
        if (byAlbum) itemsIndexed(foundAlbums, key = { _, a -> a.key }) { _, a ->
            TapeRow(a.cover, a.title, a.subtitle, stringResource(R.string.playlists_count, a.tracks.size), false, { vm.play(a.tracks, 0) }, queueAction(vm, a.tracks))
        } else itemsIndexed(found, key = { _, t -> t.id }) { i, track ->
            TrackRow(track, track.id == ui.current?.id, { vm.play(found, i) }, queueAction(vm, listOf(track)))
        }
    }
}

@Composable
private fun ListsShelf(vm: SkinPlayerViewModel) {
    val ui by vm.ui.collectAsState()
    val lists by vm.lists.collectAsState()
    var opened by rememberSaveable { mutableStateOf<Long?>(null) }
    BackHandler(opened != null) { opened = null }
    val list = lists.firstOrNull { it.list.id == opened }
    val favorites = stringResource(R.string.playlists_favorites)
    fun name(l: PhoneList) = if (l.list.isFavorites) favorites else l.list.name
    when {
        lists.isEmpty() -> Hint(stringResource(R.string.cassette_noLists))
        list == null -> LazyColumn(Modifier.fillMaxWidth()) {
            itemsIndexed(lists, key = { _, l -> l.list.id }) { _, l ->
                TapeRow(l.tracks[0].coverUrl, name(l), "", stringResource(R.string.playlists_count, l.tracks.size), false, { opened = l.list.id }, queueAction(vm, l.tracks))
            }
        }
        else -> LazyColumn(Modifier.fillMaxWidth()) {
            item { Heading("‹  ${name(list)}", Modifier.clickable { opened = null }) }
            itemsIndexed(list.tracks) { i, track -> TrackRow(track, track.id == ui.current?.id, { vm.play(list.tracks, i) }, queueAction(vm, listOf(track))) }
        }
    }
}

@Composable
private fun queueAction(vm: SkinPlayerViewModel, tracks: List<Track>): RowAction {
    val toast = LocalToast.current
    val said = if (tracks.size == 1) stringResource(R.string.toast_queued) else stringResource(R.string.toast_queuedCount, tracks.size)
    return RowAction(Icons.Rounded.Add, stringResource(R.string.menu_addToQueue)) { vm.enqueue(tracks); toast(said) }
}

/** Pestaña grabada en el metal, sin fondo ni contorno; la elegida lleva una raya roja. */
@Composable
private fun DeckTab(text: String, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) = Box(
    modifier.height(44.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Tab, onClick = onClick).semantics { selected = chosen }
        .drawBehind { if (chosen) drawRect(Deck.red, Offset(size.width * 0.2f, size.height - 6.dp.toPx()), Size(size.width * 0.6f, 3.dp.toPx())) },
    contentAlignment = Alignment.Center,
) {
    Text(text, style = Deck.engraved, color = if (chosen) Deck.ink else Deck.soft, fontSize = 13.sp, fontWeight = if (chosen) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Heading(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.fillMaxWidth().heightIn(min = 32.dp).padding(vertical = 6.dp), style = Deck.engraved, fontSize = 13.sp, fontWeight = FontWeight.Bold)

@Composable
private fun Hint(text: String) =
    Text(text, Modifier.fillMaxWidth().padding(24.dp), style = Deck.engraved, color = Deck.soft, fontSize = 14.sp, textAlign = TextAlign.Center)

@Composable
private fun Search(query: String, onChange: (String) -> Unit) = BasicTextField(
    query, onChange, singleLine = true, textStyle = Deck.engraved.copy(fontSize = 15.sp), cursorBrush = SolidColor(Deck.red),
    modifier = Modifier.fillMaxWidth().height(40.dp).drawBehind { drawRect(Deck.soft, Offset(0f, size.height - 1.5.dp.toPx()), Size(size.width, 1.5.dp.toPx())) },
) { field ->
    Box(Modifier.padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
        if (query.isEmpty()) Text(stringResource(R.string.library_search), style = Deck.engraved, color = Deck.soft, fontSize = 15.sp)
        field()
    }
}
