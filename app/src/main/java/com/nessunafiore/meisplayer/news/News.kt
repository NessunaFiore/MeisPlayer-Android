package com.nessunafiore.meisplayer.news

import com.nessunafiore.meisplayer.data.settings.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Versión con novedades que contar. Solo cambia cuando hay algo nuevo que explorar. */
const val NEWS = "3.0"

/** Se cuentan una vez, y solo a quien ya tenía la app: al instalarla de cero todo es nuevo. */
fun hasNews(seen: String?, updated: Boolean, news: String = NEWS) = updated && seen != news

/** Novedades de la versión al abrir la app tras actualizarla. */
class News(private val store: SettingsStore, updated: Boolean) {
    private val _open = MutableStateFlow(hasNews(store.getString(KEY), updated))
    val open: StateFlow<Boolean> = _open.asStateFlow()

    init { if (!updated) store.putString(KEY, NEWS) }

    fun seen() { _open.value = false; store.putString(KEY, NEWS) }

    private companion object { const val KEY = "newsSeen" }
}
