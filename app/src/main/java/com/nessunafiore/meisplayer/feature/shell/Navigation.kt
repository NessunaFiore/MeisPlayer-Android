package com.nessunafiore.meisplayer.feature.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Tab { EXPLORE, LIBRARY, KARAOKE, DOWNLOADS }

/** Pantallas apiladas sobre la pestaña activa. */
sealed interface Route {
    data object Search : Route
    data object Settings : Route
    data object About : Route
    data object Equalizer : Route
    data object Login : Route
    data object Spotify : Route
    data class Collection(val browseId: String, val title: String, val inLibrary: Boolean = false, val photo: String? = null) : Route
    /** Artista del que solo se sabe el nombre. */
    data class Artist(val name: String, val photo: String?) : Route
    data class PlaylistDetail(val id: Long, val name: String) : Route
    data object OfflineCache : Route
}

/** Navegación mínima por estado: una pestaña y una pila de rutas (reemplaza a ViewOutlet del escritorio). */
class NavState {
    var tab by mutableStateOf(Tab.EXPLORE)
    val stack = mutableStateListOf<Route>()
    var nowPlaying by mutableStateOf(false)
    var wrappedOpen by mutableStateOf(false)
    var searchQuery by mutableStateOf("")

    val top: Route? get() = stack.lastOrNull()

    fun select(t: Tab) { tab = t; stack.clear() }
    fun push(r: Route) { if (stack.lastOrNull() != r) stack.add(r) }
    fun pop(): Boolean = if (stack.isNotEmpty()) { stack.removeAt(stack.lastIndex); true } else false
}
