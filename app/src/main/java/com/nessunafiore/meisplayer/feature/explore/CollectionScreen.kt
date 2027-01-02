package com.nessunafiore.meisplayer.feature.explore

import com.nessunafiore.meisplayer.feature.library.DetailPage
import com.nessunafiore.meisplayer.streaming.InnerTubeParser
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.nessunafiore.meisplayer.artists.sameImage
import com.nessunafiore.meisplayer.core.ui.ErrorState
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.feature.library.ListSource
import com.nessunafiore.meisplayer.feature.shell.NavState

/** Álbum, lista o artista de YouTube Music. Un artista tiene su propia página, [ArtistPage]: [photo] es la que se muestra y [official], la de YouTube Music. */
@Composable
fun CollectionScreen(browseId: String, title: String, nav: NavState, inLibrary: Boolean = false, photo: String? = null, official: String? = photo) {
    val vm = graphViewModel { CollectionViewModel(catalog) }
    val pages by vm.pages.collectAsState()
    val state = pages[browseId] ?: Load.Loading
    LaunchedEffect(browseId) { vm.open(browseId, title) }
    val c = (state as? Load.Done)?.data
    val source = ListSource.Remote(browseId, c?.title.orEmpty().ifBlank { title }, c?.cover ?: c?.tracks?.firstOrNull()?.coverUrl ?: photo, c?.subtitle.orEmpty())
    if (source.isArtist && c != null && (c.tracks.isNotEmpty() || c.shelves.isNotEmpty())) { ArtistPage(browseId, c, source.title, photo, c.about.banner?.takeUnless { sameImage(it, official) }, nav); return }
    val displayTitle = source.title
    if (source.isArtist) {
        Column(Modifier.fillMaxSize()) { PageTitle(displayTitle); if (state == Load.Loading) LoadingState() else ErrorState({ vm.open(browseId, title) }) }
        return
    }
    DetailPage(
        source, displayTitle, InnerTubeParser.withoutKind(source.detail).substringBefore(" • "), source.cover, if (state == Load.Loading) null else c?.tracks.orEmpty(), nav, inLibrary = inLibrary,
    ) { ErrorState({ vm.open(browseId, title) }, Modifier) }
}
