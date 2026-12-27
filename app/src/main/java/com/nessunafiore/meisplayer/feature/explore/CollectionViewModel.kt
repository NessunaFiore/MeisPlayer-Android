package com.nessunafiore.meisplayer.feature.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.core.util.load
import com.nessunafiore.meisplayer.streaming.source.MusicCatalog
import com.nessunafiore.meisplayer.streaming.source.MusicCollection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CollectionViewModel(private val catalog: MusicCatalog) : ViewModel() {
    /** Por identificador: al volver de un disco, el artista sigue como estaba. */
    private val _pages = MutableStateFlow<Map<String, Load<MusicCollection>>>(emptyMap())
    val pages: StateFlow<Map<String, Load<MusicCollection>>> = _pages.asStateFlow()

    private val asked = HashMap<String, Long>()

    /** Una página reciente se reutiliza; pasado un rato se pide otra vez, porque las listas cambian. */
    fun open(id: String, title: String) {
        val known = _pages.value[id]
        val fresh = System.currentTimeMillis() - (asked[id] ?: 0) < FRESH_MS
        if (known == Load.Loading || (known is Load.Done && fresh)) return
        asked[id] = System.currentTimeMillis()
        _pages.update { it + (id to Load.Loading) }
        viewModelScope.launch { val page = load { catalog.collection(id, title) }; _pages.update { it + (id to page) } }
    }

    private companion object { const val FRESH_MS = 5 * 60_000L }
}
