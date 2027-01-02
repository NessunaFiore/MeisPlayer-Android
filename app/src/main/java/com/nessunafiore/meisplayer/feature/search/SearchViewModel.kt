package com.nessunafiore.meisplayer.feature.search

import androidx.compose.runtime.Composable
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.core.util.load
import com.nessunafiore.meisplayer.data.search.SearchHistoryStore
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.source.FoundLists
import com.nessunafiore.meisplayer.streaming.source.MusicCatalog
import com.nessunafiore.meisplayer.streaming.source.SourceId
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Busca en todas las fuentes a la vez; cada una muestra su resultado en cuanto responde. */
class SearchViewModel(
    private val catalog: MusicCatalog,
    private val historyStore: SearchHistoryStore,
) : ViewModel() {
    val history: StateFlow<List<String>> = historyStore.items
    private val _results = MutableStateFlow<Map<SourceId, Load<List<Track>>>>(emptyMap())
    val results: StateFlow<Map<SourceId, Load<List<Track>>>> = _results.asStateFlow()
    /** Artistas y listas; null mientras se buscan. */
    private val _lists = MutableStateFlow<FoundLists?>(FoundLists())
    val lists: StateFlow<FoundLists?> = _lists.asStateFlow()
    private var asked: Any? = null
    private var job: Job? = null

    fun rememberQuery(query: String) = historyStore.add(query)
    fun removeHistory(query: String) = historyStore.remove(query)
    fun clearHistory() = historyStore.clear()

    fun search(query: String, force: Boolean = false) {
        val sources = catalog.enabled
        val key = query to sources.map { it.id }
        // Al volver a la pantalla se conserva lo encontrado, salvo que algo fallara.
        if (!force && key == asked && _results.value.values.none { it == Load.Failed }) return
        asked = key
        job?.cancel()
        if (query.isBlank()) { _results.value = emptyMap(); _lists.value = FoundLists(); return }
        job = viewModelScope.launch {
            if (!force) delay(TYPING_MS)
            _results.value = sources.associate { it.id to Load.Loading }
            _lists.value = null
            launch { _lists.value = (load { catalog.searchLists(query) } as? Load.Done)?.data ?: FoundLists() }
            sources.forEach { source ->
                launch { val found = load { source.search(query) }; _results.update { it + (source.id to found) } }
            }
        }
    }

    private companion object { const val TYPING_MS = 450L }
}

@Composable
fun searchViewModel() = graphViewModel { SearchViewModel(catalog, searchHistory) }
