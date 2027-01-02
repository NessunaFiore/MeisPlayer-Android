package com.nessunafiore.meisplayer.feature.library

import java.text.CollationKey
import android.content.res.Resources
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.artists.of
import com.nessunafiore.meisplayer.core.ui.GridCard
import com.nessunafiore.meisplayer.core.ui.ListRow
import com.nessunafiore.meisplayer.data.db.ArtistPhoto
import com.nessunafiore.meisplayer.data.library.Group
import com.nessunafiore.meisplayer.data.library.LibraryContent
import com.nessunafiore.meisplayer.data.pins.Pin
import com.nessunafiore.meisplayer.data.pins.PinKind
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.Card
import com.nessunafiore.meisplayer.streaming.InnerTubeParser
import java.text.Collator

enum class EntryType { ALBUM, ARTIST, PLAYLIST, FOLDER }

/** Un álbum, artista, playlist o carpeta de la biblioteca, listo para dibujarse en cuadrícula o en lista. */
data class LibraryEntry(
    val key: String, val title: String, val subtitle: String, val cover: String?, val source: ListSource?, val type: EntryType,
    /** Lo que se ve si no hay portada. */
    val icon: ImageVector = Icons.Rounded.MusicNote, val badge: ImageVector? = null, val open: () -> Unit,
) {
    val round get() = type == EntryType.ARTIST
}

/** Orden por nombre sin mayúsculas ni acentos: «Ángel» va con la A. Recuerda lo ya calculado, porque la lista se rehace con cada foto que llega. */
class NameOrder {
    private val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
    private val known = HashMap<String, CollationKey>()
    fun of(name: String): CollationKey = known.getOrPut(name) { collator.getCollationKey(name) }
}

/** La biblioteca en una sola lista: primero lo fijado, en su orden, y después lo demás por nombre. */
fun arrange(pinned: List<LibraryEntry>, rest: List<LibraryEntry>, order: NameOrder = NameOrder()): List<LibraryEntry> {
    val top = pinned.distinctBy { it.key }
    val known = top.mapTo(HashSet()) { it.key }
    return top.map { it.copy(badge = Icons.Rounded.PushPin) } +
        rest.filter { it.key !in known }.distinctBy { it.key }.sortedBy { order.of(it.title) }
}

/** Convierte cada cosa de la biblioteca en una entrada: la pantalla, su búsqueda y lo fijado en el inicio las muestran igual. */
class LibraryEntries(private val text: Resources, private val nav: NavState, private val photos: Map<String, ArtistPhoto>) {
    private fun songs(count: Int) = text.getString(R.string.library_tracks, count.toString())
    private fun album(artist: String) = if (artist.isBlank()) text.getString(R.string.table_album) else text.getString(R.string.kind_album, artist)

    fun of(list: Playlist): LibraryEntry {
        val name = if (list.isFavorites) text.getString(R.string.playlists_favorites) else list.name
        return LibraryEntry(
            "list:${list.id}", name, if (list.isAlbum) album(list.artist) else text.getString(R.string.kind_playlist, songs(list.count)), list.cover,
            ListSource.Saved(list.id, name), if (list.isAlbum) EntryType.ALBUM else EntryType.PLAYLIST,
            if (list.isFavorites) Icons.Rounded.Favorite else Icons.Rounded.MusicNote, if (list.isAlbum) Icons.Rounded.CloudQueue else null,
        ) { nav.push(Route.PlaylistDetail(list.id, name, list.isAlbum)) }
    }

    fun of(kind: GroupKind, group: Group) = LibraryEntry(
        group.key, group.title,
        when (kind) {
            GroupKind.ALBUM -> album(group.subtitle)
            GroupKind.ARTIST -> text.getString(R.string.kind_artist, songs(group.tracks.size))
            GroupKind.FOLDER -> songs(group.tracks.size)
        },
        (if (kind == GroupKind.ARTIST) photos.of(group.title) else null) ?: group.cover, ListSource.Grouped(kind, group),
        when (kind) { GroupKind.ALBUM -> EntryType.ALBUM; GroupKind.ARTIST -> EntryType.ARTIST; GroupKind.FOLDER -> EntryType.FOLDER },
    ) { nav.push(Route.LocalGroup(kind, group.key)) }

    /** Playlist que lleva la app: se ve como las demás, con su icono de portada. */
    fun of(kind: AutoList, tracks: List<Track>): LibraryEntry {
        val name = text.getString(kind.label)
        return LibraryEntry(
            "auto:$kind", name, text.getString(R.string.kind_playlist, songs(tracks.size)), null, ListSource.Auto(kind, name, tracks), EntryType.PLAYLIST, kind.icon,
        ) { nav.push(Route.Auto(kind)) }
    }

    /** Playlist de la cuenta de YouTube; [index] evita claves repetidas si la cuenta la trae dos veces. */
    fun of(card: Card, index: Int): LibraryEntry {
        val detail = InnerTubeParser.withoutKind(card.subtitle)
        val source = card.browseId?.let { ListSource.Remote(it, card.title, card.cover, detail) }
        return LibraryEntry("account:$index:${card.browseId}", card.title, if (detail.isBlank()) text.getString(R.string.kind_playlist, "YouTube Music") else text.getString(R.string.kind_playlist, detail), card.cover, source, EntryType.PLAYLIST) {
            source?.let { nav.push(Route.Collection(it.browseId, card.title, inLibrary = true, photo = card.cover)) }
        }
    }

    /** Lo fijado con sus datos de ahora: una playlist pudo cambiar de nombre o de portada. Null si es una canción o ya no existe. */
    fun of(pin: Pin, lists: List<Playlist>, content: LibraryContent): LibraryEntry? = when {
        pin.kind == PinKind.SONG -> null
        pin.ref.startsWith(Pin.LIST) -> lists.firstOrNull { Pin.LIST + it.id == pin.ref }?.let(::of)
        pin.ref.startsWith(Pin.GROUP) -> {
            val kind = if (pin.kind == PinKind.ARTIST) GroupKind.ARTIST else GroupKind.ALBUM
            val key = pin.ref.removePrefix(Pin.GROUP)
            val group = content.groups(kind).firstOrNull { it.key == key }
            // Mientras se lee la biblioteca se muestra como se fijó.
            if (group != null) of(kind, group) else if (content.ready) null else entry(pin, key, null) { nav.push(Route.LocalGroup(kind, key)) }
        }
        else -> {
            val id = pin.ref.removePrefix(Pin.YOUTUBE)
            lists.firstOrNull { it.source == id }?.let(::of) ?: entry(pin, pin.ref, ListSource.Remote(id, pin.title, pin.cover, pin.subtitle)) { nav.push(Route.Collection(id, pin.title, photo = pin.cover)) }
        }
    }

    private fun entry(pin: Pin, key: String, source: ListSource?, open: () -> Unit) = LibraryEntry(
        key, pin.title,
        when (pin.kind) {
            PinKind.ALBUM -> album(pin.subtitle)
            PinKind.ARTIST -> text.getString(R.string.table_artist)
            else -> text.getString(R.string.kind_playlist, pin.subtitle.ifBlank { "YouTube Music" })
        },
        pin.cover, source, when (pin.kind) { PinKind.ALBUM -> EntryType.ALBUM; PinKind.ARTIST -> EntryType.ARTIST; else -> EntryType.PLAYLIST }, open = open,
    )
}

@Composable
fun rememberLibraryEntries(nav: NavState): LibraryEntries {
    val text = LocalContext.current.resources
    val photos by libraryViewModel().photos.collectAsState()
    return remember(text, nav, photos) { LibraryEntries(text, nav, photos) }
}

@Composable
fun EntryCard(entry: LibraryEntry, onPlay: (ListSource) -> Unit, onMenu: (ListSource) -> Unit) = GridCard(
    entry.title, entry.subtitle, entry.cover, entry.open, badge = entry.badge, round = entry.round, playSize = 32.dp, icon = entry.icon,
    onLong = entry.source?.let { { onMenu(it) } }, onPlay = entry.source?.takeUnless { entry.round }?.let { { onPlay(it) } },
)

@Composable
fun EntryRow(entry: LibraryEntry, modifier: Modifier = Modifier, onMenu: (ListSource) -> Unit) =
    ListRow(entry.title, entry.subtitle, entry.cover, entry.open, modifier, entry.badge, entry.source?.let { { onMenu(it) } }, entry.round, entry.icon)
