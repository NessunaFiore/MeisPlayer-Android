package com.nessunafiore.meisplayer.feature.search

import com.nessunafiore.meisplayer.feature.explore.CarouselSkeleton
import com.nessunafiore.meisplayer.core.ui.TextBone
import com.nessunafiore.meisplayer.core.theme.Space
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.SectionTitle
import com.nessunafiore.meisplayer.feature.explore.ArtistView
import com.nessunafiore.meisplayer.feature.explore.CardKind
import com.nessunafiore.meisplayer.feature.explore.CardView
import com.nessunafiore.meisplayer.feature.explore.Carousel
import com.nessunafiore.meisplayer.feature.library.ListMenu
import com.nessunafiore.meisplayer.feature.library.ListSource
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.streaming.Card
import com.nessunafiore.meisplayer.streaming.source.FoundLists

/** Pequeñas a propósito: debajo se tiene que ver que hay una lista de canciones. */
private val ArtistSize = 68.dp
private val ListSize = 92.dp
/** Siempre dos renglones de nombre: así la fila mide igual cargando que con cualquier resultado. */
private const val NAME_LINES = 2

/** Artistas y, después, playlists y álbumes. Al tocar uno se abren sus canciones. */
@Composable
fun FoundRows(found: FoundLists?, nav: NavState) {
    if (found == null) {
        Column {
            CarouselSkeleton(ArtistSize, round = true, nameLines = NAME_LINES) { TitleBone() }
            CarouselSkeleton(ListSize) { TitleBone() }
        }
        return
    }
    var menu by remember { mutableStateOf<ListSource?>(null) }
    val open = { c: Card -> c.browseId?.let { nav.push(Route.Collection(it, c.title, photo = c.cover)) }; Unit }
    Column {
        if (found.artists.isNotEmpty()) {
            SectionTitle(stringResource(R.string.library_artists))
            Carousel { items(found.artists, contentType = { "artist" }) { c -> ArtistView(c.title, c.cover, ArtistSize, onLong = c.browseId?.let { { menu = ListSource.Remote(it, c.title, c.cover) } }, minLines = NAME_LINES) { open(c) } } }
        }
        if (found.lists.isNotEmpty()) {
            SectionTitle(stringResource(R.string.search_lists))
            Carousel {
                items(found.lists, contentType = { "list" }) { c ->
                    val source = ListSource.Remote(c.browseId.orEmpty(), c.title, c.cover, c.subtitle)
                    CardView(c.title, c.subtitle, c.cover, ListSize, CardKind.of(c), onLong = { menu = source }) { open(c) }
                }
            }
        }
    }
    menu?.let { ListMenu(it) { menu = null } }
}

/** Hueco de [SectionTitle]. */
@Composable
internal fun TitleBone() = TextBone(130.dp, MaterialTheme.typography.titleLarge, Modifier.padding(horizontal = Space.s4, vertical = Space.s2))
