package com.nessunafiore.meisplayer.feature.search

import kotlinx.coroutines.coroutineScope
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

    /** Búsquedas recientes completas: al volver a una se muestra al instante, sin pedirla otra vez. */
    private val cache = object : LinkedHashMap<Any, Saved>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Any, Saved>?) = size > CACHED
    }
    private class Saved(val results: Map<SourceId, Load<List<Track>>>, val lists: FoundLists, val at: Long)
    /** Se espera a que termine de escribir. */
    private var typing = false

    /** [now]: no espera a que se termine de escribir. [force]: repite lo que falló y conserva lo demás. */
    fun search(query: String, now: Boolean = false, force: Boolean = false) {
        val sources = catalog.enabled
        val key = query to sources.map { it.id }
        // Al volver a la pantalla se conserva lo encontrado, salvo que algo fallara.
        if (!force && key == asked && !(now && typing) && _results.value.values.none { it == Load.Failed }) return
        val again = key == asked && !typing
        asked = key
        typing = false
        job?.cancel()
        if (query.isBlank()) { _results.value = emptyMap(); _lists.value = FoundLists(); return }
        cache[key]?.takeIf { System.currentTimeMillis() - it.at < FRESH_MS }?.let { _results.value = it.results; _lists.value = it.lists; return }
        val kept = if (again) _results.value.filterValues { it is Load.Done } else emptyMap()
        val keptLists = if (again) _lists.value?.takeIf { it != FoundLists() } else null
        fun wait() { _results.value = sources.associate { it.id to (kept[it.id] ?: Load.Loading) }; _lists.value = keptLists }
        // Mientras se escribe sigue lo anterior; si no había nada, ya se ve que se está buscando.
        if (now || force || _results.value.isEmpty()) wait()
        typing = !now && !force
        job = viewModelScope.launch {
            if (typing) { delay(TYPING_MS); typing = false; wait() }
            coroutineScope {
                if (keptLists == null) launch { _lists.value = (load { catalog.searchLists(query) } as? Load.Done)?.data ?: FoundLists() }
                sources.filter { it.id !in kept }.forEach { source ->
                    launch { val found = load { source.search(query) }; _results.update { it + (source.id to found) } }
                }
            }
            val results = _results.value
            // Sin artistas ni listas puede que esa parte no respondiera: no se da por buena.
            val lists = _lists.value?.takeIf { it != FoundLists() } ?: return@launch
            if (results.values.all { it is Load.Done }) cache[key] = Saved(results, lists, System.currentTimeMillis())
        }
    }

    private companion object {
        const val TYPING_MS = 450L
        const val FRESH_MS = 10 * 60_000L
        const val CACHED = 20
    }
}

@Composable
fun searchViewModel() = graphViewModel { SearchViewModel(catalog, searchHistory) }
