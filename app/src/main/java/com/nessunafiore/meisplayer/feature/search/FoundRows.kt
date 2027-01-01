package com.nessunafiore.meisplayer.feature.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.nessunafiore.meisplayer.core.ui.LoadingState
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
/** Lo que ocupan las dos filas, para que las canciones no salten al llegar. */
private val RowsHeight = 300.dp

/** Artistas y, después, playlists y álbumes. Al tocar uno se abren sus canciones. */
@Composable
fun FoundRows(found: FoundLists?, nav: NavState) {
    if (found == null) {
        Box(Modifier.fillMaxWidth().height(RowsHeight)) { LoadingState() }
        return
    }
    var menu by remember { mutableStateOf<ListSource?>(null) }
    val open = { c: Card -> c.browseId?.let { nav.push(Route.Collection(it, c.title, photo = c.cover)) }; Unit }
    Column {
        if (found.artists.isNotEmpty()) {
            SectionTitle(stringResource(R.string.library_artists))
            Carousel { items(found.artists, contentType = { "artist" }) { c -> ArtistView(c.title, c.cover, ArtistSize) { open(c) } } }
        }
        if (found.lists.isNotEmpty()) {
            SectionTitle(stringResource(R.string.search_lists))
            Carousel {
                items(found.lists, contentType = { "list" }) { c ->
                    val source = ListSource.Remote(c.browseId.orEmpty(), c.title)
                    CardView(c.title, c.subtitle, c.cover, ListSize, CardKind.of(c), onLong = { menu = source }) { open(c) }
                }
            }
        }
    }
    menu?.let { ListMenu(it) { menu = null } }
}
