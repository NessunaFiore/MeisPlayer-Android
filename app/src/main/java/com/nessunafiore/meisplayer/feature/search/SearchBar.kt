package com.nessunafiore.meisplayer.feature.search

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.feature.shell.NavState

/** Campo de búsqueda; va en el encabezado, al lado del botón de volver. */
@Composable
fun SearchBar(nav: NavState, modifier: Modifier = Modifier) {
    val vm = searchViewModel()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val query = nav.searchQuery
    // Al volver de un artista o una lista, el teclado taparía los resultados.
    LaunchedEffect(Unit) { if (nav.searchQuery.isBlank()) runCatching { focus.requestFocus() } }
    OutlinedTextField(
        query,
        { nav.searchQuery = it },
        modifier.focusRequester(focus),
        singleLine = true,
        shape = Radius.full,
        placeholder = { Text(stringResource(R.string.topbar_search), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = if (query.isNotEmpty()) {
            { IconButton(onClick = { nav.searchQuery = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.search_clear)) } }
        } else null,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            if (query.isNotBlank()) {
                vm.rememberQuery(query)
                vm.search(query, force = true)
                keyboard?.hide()
            }
        }),
    )
}
