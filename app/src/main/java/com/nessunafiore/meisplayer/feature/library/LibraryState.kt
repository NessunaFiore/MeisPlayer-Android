package com.nessunafiore.meisplayer.feature.library

import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.graphViewModel

/** Filtros rápidos: qué parte de la biblioteca se ve. Sin ninguno, toda. */
enum class LibraryFilter(@StringRes val label: Int) {
    SONGS(R.string.library_songs),
    ALBUMS(R.string.library_albums),
    ARTISTS(R.string.library_artists),
    PLAYLISTS(R.string.library_playlists),
    DEVICE(R.string.library_device),
}

/** Lo que comparten la biblioteca y los botones del encabezado. Sigue igual al volver de un álbum o de otra pestaña. */
class LibraryState : ViewModel() {
    var filter by mutableStateOf<LibraryFilter?>(null)
    var creating by mutableStateOf(false)
    var query by mutableStateOf("")
    val grid = LazyGridState()
}

@Composable
fun libraryState() = graphViewModel { LibraryState() }
