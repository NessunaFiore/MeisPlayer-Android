package com.nessunafiore.meisplayer.feature.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.SearchField
import com.nessunafiore.meisplayer.feature.shell.NavState

/** Búsqueda en línea; va en el encabezado, al lado del botón de volver. */
@Composable
fun SearchBar(nav: NavState, modifier: Modifier = Modifier) {
    val vm = searchViewModel()
    SearchField(nav.searchQuery, { nav.searchQuery = it }, stringResource(R.string.topbar_search), modifier) { query ->
        vm.rememberQuery(query)
        vm.search(query, now = true)
    }
}
