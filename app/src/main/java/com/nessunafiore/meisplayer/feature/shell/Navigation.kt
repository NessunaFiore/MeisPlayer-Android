package com.nessunafiore.meisplayer.feature.shell

import com.nessunafiore.meisplayer.feature.library.ListSource
import com.nessunafiore.meisplayer.feature.library.GroupKind
import com.nessunafiore.meisplayer.feature.library.AutoList
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.ui.graphics.vector.ImageVector
import com.nessunafiore.meisplayer.R
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.feature.settings.SettingsPage
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Pestañas del menú, en su orden de siempre. [fixed]: no se puede ocultar, para que siempre haya a dónde volver. */
enum class Tab(@StringRes val label: Int, val icon: ImageVector, val fixed: Boolean = false) {
    EXPLORE(R.string.nav_explore, Icons.Rounded.Explore, fixed = true),
    LIBRARY(R.string.nav_library, Icons.Rounded.LibraryMusic),
    KARAOKE(R.string.nav_lyrics, Icons.Rounded.Mic),
    DOWNLOADS(R.string.nav_downloads, Icons.Rounded.Download),
}

/** Todas las pestañas en el orden elegido; las que no estén en él van al final. */
fun orderedTabs(order: List<String>): List<Tab> = (order.mapNotNull { key -> Tab.entries.firstOrNull { it.name == key } } + Tab.entries).distinct()

/** Las que se ven en el menú. */
fun visibleTabs(order: List<String>, hidden: Set<String>): List<Tab> = orderedTabs(order).filter { it.fixed || it.name !in hidden }

/** Pantallas apiladas sobre la pestaña activa. */
sealed interface Route {
    data object Search : Route
    data object Settings : Route
    data class SettingsSection(val page: SettingsPage) : Route
    data object About : Route
    data object Equalizer : Route
    data object Login : Route
    data object Spotify : Route
    data class Collection(val browseId: String, val title: String, val inLibrary: Boolean = false, val photo: String? = null) : Route
    /** Artista del que solo se sabe el nombre. */
    data class Artist(val name: String, val photo: String?) : Route
    data class PlaylistDetail(val id: Long, val name: String, val album: Boolean = false) : Route
    /** Playlist que lleva la app: Local, YouTube o Sin conexión. */
    data class Auto(val kind: AutoList) : Route
    /** Álbum, artista o carpeta formado con las canciones de la biblioteca. */
    data class LocalGroup(val kind: GroupKind, val key: String) : Route
    /** Búsqueda solo dentro de la biblioteca. */
    data object LibrarySearch : Route

    /** Álbumes, playlists y carpetas llevan su propio encabezado sobre la portada. */
    val immersive get() = when (this) {
        is PlaylistDetail, is Auto -> true
        is LocalGroup -> kind != GroupKind.ARTIST
        is Collection -> !ListSource.Remote(browseId, title).isArtist
        else -> false
    }
}

/** Navegación mínima por estado: una pestaña y una pila de rutas (reemplaza a ViewOutlet del escritorio). Sigue igual al recrear la pantalla, como al cambiar de idioma. */
class NavState : ViewModel() {
    var tab by mutableStateOf(Tab.EXPLORE)
    val stack = mutableStateListOf<Route>()
    var nowPlaying by mutableStateOf(false)
    var wrappedOpen by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    /** Quién tiene una portada bajo la barra de estado; null si nadie. */
    var overCover by mutableStateOf<Any?>(null)

    val top: Route? get() = stack.lastOrNull()

    fun select(t: Tab) { tab = t; stack.clear() }
    fun push(r: Route) { if (stack.lastOrNull() != r) stack.add(r) }
    fun pop(): Boolean = if (stack.isNotEmpty()) { stack.removeAt(stack.lastIndex); true } else false
}
