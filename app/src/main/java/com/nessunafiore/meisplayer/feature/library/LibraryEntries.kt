package com.nessunafiore.meisplayer.feature.library

import android.content.res.Resources
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.artists.of
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.GridCard
import com.nessunafiore.meisplayer.core.ui.ListRow
import com.nessunafiore.meisplayer.core.ui.pressScale
import com.nessunafiore.meisplayer.data.db.ArtistPhoto
import com.nessunafiore.meisplayer.data.library.Group
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.streaming.Card

/** Un álbum, artista, playlist o carpeta de la biblioteca, listo para dibujarse en cuadrícula o en lista. */
class LibraryEntry(
    val key: String, val title: String, val subtitle: String, val cover: String?, val source: ListSource?,
    val round: Boolean = false, val badge: ImageVector? = null, val open: () -> Unit,
)

/** Convierte cada cosa de la biblioteca en una entrada: la pantalla y su búsqueda las muestran igual. */
class LibraryEntries(private val text: Resources, private val nav: NavState, private val photos: Map<String, ArtistPhoto>) {
    fun of(list: Playlist) = LibraryEntry(
        "list:${list.id}", list.name, if (list.isAlbum && list.artist.isNotBlank()) list.artist else text.getString(R.string.playlists_count, list.count.toString()),
        list.cover, ListSource.Saved(list.id, list.name), badge = if (list.isAlbum) Icons.Rounded.CloudQueue else null,
    ) { nav.push(Route.PlaylistDetail(list.id, list.name, list.isAlbum)) }

    fun of(kind: GroupKind, group: Group) = LibraryEntry(
        group.key, group.title, if (kind == GroupKind.ALBUM) group.subtitle else text.getString(R.string.library_tracks, group.tracks.size),
        (if (kind == GroupKind.ARTIST) photos.of(group.title) else null) ?: group.cover, ListSource.Grouped(kind, group), round = kind == GroupKind.ARTIST,
    ) { nav.push(Route.LocalGroup(kind, group.key)) }

    /** Playlist de la cuenta de YouTube; [index] evita claves repetidas si la cuenta la trae dos veces. */
    fun of(card: Card, index: Int): LibraryEntry {
        val source = card.browseId?.let { ListSource.Remote(it, card.title, card.cover, card.subtitle) }
        return LibraryEntry("account:$index:${card.browseId}", card.title, card.subtitle, card.cover, source) {
            source?.let { nav.push(Route.Collection(it.browseId, card.title, inLibrary = true)) }
        }
    }
}

@Composable
fun rememberLibraryEntries(nav: NavState): LibraryEntries {
    val text = LocalContext.current.resources
    val photos by libraryViewModel().photos.collectAsState()
    return remember(text, nav, photos) { LibraryEntries(text, nav, photos) }
}

@Composable
fun EntryCard(entry: LibraryEntry, onPlay: (ListSource) -> Unit, onMenu: (ListSource) -> Unit) = GridCard(
    entry.title, entry.subtitle, entry.cover, entry.open, badge = entry.badge, round = entry.round, playSize = 32.dp,
    onLong = entry.source?.let { { onMenu(it) } }, onPlay = entry.source?.takeUnless { entry.round }?.let { { onPlay(it) } },
)

@Composable
fun EntryRow(entry: LibraryEntry, modifier: Modifier = Modifier, onMenu: (ListSource) -> Unit) =
    ListRow(entry.title, entry.subtitle, entry.cover, entry.open, modifier, entry.badge, entry.source?.let { { onMenu(it) } }, entry.round)

/** Portada de las playlists que lleva la app: un icono sobre el acento, para no confundirlas con las del usuario. */
@Composable
fun AutoCover(icon: ImageVector, size: Dp) {
    val p = Meis.palette
    Box(Modifier.size(size).clip(Radius.md).background(Brush.linearGradient(listOf(p.accent, lerp(p.accent, p.bg, 0.45f)))), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = p.onAccent, modifier = Modifier.size(size * 0.5f))
    }
}

class AutoTile(val icon: ImageVector, val title: String, val count: Int, val onLong: (() -> Unit)? = null, val open: () -> Unit)

/** Playlists que lleva la app, de dos en dos y siempre arriba. */
@Composable
fun AutoTiles(tiles: List<AutoTile>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s2)) {
        for (pair in tiles.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            for (tile in pair) Tile(tile, Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tile(tile: AutoTile, modifier: Modifier) {
    val p = Meis.palette
    val src = remember { MutableInteractionSource() }
    Row(
        modifier.pressScale(src).clip(Radius.md).background(p.surface).border(1.dp, p.border, Radius.md)
            .combinedClickable(src, null, onLongClick = tile.onLong, onClick = tile.open).padding(Space.s2),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        AutoCover(tile.icon, 40.dp)
        Column(Modifier.weight(1f)) {
            Ellipsis(tile.title, bold = true)
            Text("${tile.count}", style = MaterialTheme.typography.bodySmall, color = p.textMuted, maxLines = 1)
        }
    }
}
