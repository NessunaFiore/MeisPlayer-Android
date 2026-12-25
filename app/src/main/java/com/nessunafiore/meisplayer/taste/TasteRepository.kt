package com.nessunafiore.meisplayer.taste

import com.nessunafiore.meisplayer.data.db.HistoryDao
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lo aprendido del oyente. Nada de esto sale del teléfono. */
data class Taste(
    val recent: List<Track> = emptyList(),
    val frequent: List<Track> = emptyList(),
    val artists: List<Track> = emptyList(),
    val genres: Map<String, Int> = emptyMap(),
    val plays: Int = 0,
)

class TasteRepository(private val scope: CoroutineScope, private val dao: HistoryDao, private val settings: SettingsStore) {
    private val _taste = MutableStateFlow(Taste())
    val taste: StateFlow<Taste> = _taste.asStateFlow()

    init { scope.launch { load() } }

    suspend fun load(): Taste = withContext(Dispatchers.IO) {
        Taste(dao.recent(SHOWN), dao.frequent(SHOWN), dao.topArtists(SHOWN), dao.genres(), dao.count()).also { _taste.value = it }
    }

    fun record(track: Track) {
        if (!settings.value.historyEnabled) return
        scope.launch(Dispatchers.IO) { dao.record(track); load() }
    }

    fun clear() { scope.launch(Dispatchers.IO) { dao.clear(); load() } }

    companion object { private const val SHOWN = 20 }
}
