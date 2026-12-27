package com.nessunafiore.meisplayer.feature.spotify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.core.util.load
import com.nessunafiore.meisplayer.spotify.ImportResult
import com.nessunafiore.meisplayer.spotify.SpotifyApi
import com.nessunafiore.meisplayer.spotify.SpotifyAuth
import com.nessunafiore.meisplayer.spotify.SpotifyImporter
import com.nessunafiore.meisplayer.spotify.SpotifyPlaylist
import com.nessunafiore.meisplayer.spotify.SpotifyState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** [appScope] mantiene viva la copia de una lista aunque se cierre la pantalla. */
class SpotifyViewModel(
    private val auth: SpotifyAuth, private val api: SpotifyApi, private val importer: SpotifyImporter, private val appScope: CoroutineScope,
) : ViewModel() {
    val connection = auth.state
    val progress = importer.progress
    private val _lists = MutableStateFlow<Load<List<SpotifyPlaylist>>>(Load.Loading)
    val lists: StateFlow<Load<List<SpotifyPlaylist>>> = _lists.asStateFlow()
    private var job: Job? = null

    fun loadLists() {
        job?.cancel()
        _lists.value = Load.Loading
        if (connection.value == SpotifyState.CONNECTED) job = viewModelScope.launch { _lists.value = load { api.playlists() } }
    }

    /** Copia la lista a "Guardadas"; avisa con las canciones encontradas y el total, o null si falló. */
    fun import(list: SpotifyPlaylist, onDone: (Pair<Int, Int>?) -> Unit) = bring(onDone) { importer.import(list) }
    /** Lo mismo con el enlace de una lista pública, sin claves. */
    fun import(link: String, onDone: (Pair<Int, Int>?) -> Unit) = bring(onDone) { importer.import(link) }

    private fun bring(onDone: (Pair<Int, Int>?) -> Unit, copy: suspend () -> ImportResult) {
        appScope.launch(Dispatchers.Main) { onDone(runCatching { copy() }.getOrNull()?.let { it.found to it.total }) }
    }

    fun saveClientId(id: String) { auth.saveClientId(id) }
    fun authorize(): Boolean = auth.authorize()
    fun forget() { auth.forget() }
}
