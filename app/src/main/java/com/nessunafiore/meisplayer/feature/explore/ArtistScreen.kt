package com.nessunafiore.meisplayer.feature.explore

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.nessunafiore.meisplayer.core.ui.ErrorState
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route

/** Página de un artista abierta por su nombre. Si no tiene, al menos se busca. */
@Composable
fun ArtistScreen(route: Route.Artist, nav: NavState) {
    val name = route.name
    val vm = graphViewModel { ArtistViewModel(yt) }
    val pages by vm.pages.collectAsState()
    val page = pages[name] ?: Load.Loading
    LaunchedEffect(name) { vm.open(name) }
    val found = (page as? Load.Done)?.data
    if (found != null) { CollectionScreen(found.id, name, nav, photo = route.photo ?: found.photo, official = found.photo); return }
    LaunchedEffect(page) {
        if (page is Load.Done && nav.top == route) { nav.pop(); nav.searchQuery = name; nav.push(Route.Search) }
    }
    Column(Modifier.fillMaxSize()) {
        PageTitle(name)
        if (page == Load.Failed) ErrorState({ vm.open(name) }) else LoadingState()
    }
}
