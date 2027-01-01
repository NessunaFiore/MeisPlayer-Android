package com.nessunafiore.meisplayer.feature.mp3

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Cada pantalla del reproductor. */
sealed interface Page {
    data object Home : Page
    data object Music : Page
    data object Settings : Page
    data object Colors : Page
    data object Lists : Page
    data object Artists : Page
    data object Albums : Page
    data object Songs : Page
    data object Letters : Page
    data object Queue : Page
    data object Now : Page
    data class OfList(val id: Long, val name: String) : Page
    data class OfArtist(val key: String, val name: String) : Page
    data class OfAlbum(val key: String, val name: String) : Page
    data class Letter(val initial: String) : Page
}

/** Lo que enseña «Sonando ahora»; el centro de la rueda pasa de una a otra. */
enum class NowMode { INFO, SCRUB, LYRICS, COVER }

/** Una pantalla abierta y la fila en la que se quedó. */
class Stop(val page: Page, at: Int = 0) {
    var at by mutableIntStateOf(at)
    /** Primera fila que se ve. */
    var top = at - 3
}

/** Menús por niveles: el centro entra y Menú vuelve, recordando la fila de cada uno. */
class Mp3Nav {
    private val stack = mutableStateListOf(Stop(Page.Home))
    val here: Stop get() = stack.last()
    val deep: Boolean get() = stack.size > 1
    var forward by mutableStateOf(true)
        private set
    var mode by mutableStateOf(NowMode.INFO)

    fun open(page: Page, at: Int = 0) {
        if (here.page == page) return
        if (page == Page.Now) stack.removeAll { it.page == Page.Now }
        forward = true
        stack.add(Stop(page, at))
    }

    fun openNow(show: NowMode = NowMode.INFO) { mode = show; open(Page.Now) }

    /** Falso si ya se está en el principio. */
    fun back(): Boolean {
        if (here.page == Page.Now && mode != NowMode.INFO) { mode = NowMode.INFO; return true }
        if (!deep) return false
        forward = false
        stack.removeAt(stack.lastIndex)
        return true
    }

    fun home() {
        if (!deep) return
        forward = false
        mode = NowMode.INFO
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    /** Falso si no hay más filas hacia ese lado. */
    fun move(by: Int, count: Int): Boolean {
        val to = (here.at + by).coerceIn(0, (count - 1).coerceAtLeast(0))
        if (to == here.at) return false
        here.at = to
        return true
    }
}

/** La lista solo se mueve cuando la fila elegida se sale de lo que se ve. */
fun scrollTop(top: Int, at: Int, visible: Int, count: Int): Int {
    val kept = top.coerceIn(0, (count - visible).coerceAtLeast(0))
    return when {
        at < kept -> at
        at >= kept + visible -> at - visible + 1
        else -> kept
    }
}

/** Letra con la que se busca una canción; los números y signos van juntos. */
fun initialOf(title: String): String {
    val first = java.text.Normalizer.normalize(title, java.text.Normalizer.Form.NFD).firstOrNull { it.isLetterOrDigit() }
    return if (first == null || first.isDigit()) "#" else first.uppercase()
}
