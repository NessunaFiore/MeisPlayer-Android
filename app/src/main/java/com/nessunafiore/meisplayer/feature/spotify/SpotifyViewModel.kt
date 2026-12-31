package com.nessunafiore.meisplayer.feature.spotify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.core.util.load
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.spotify.ImportResult
import com.nessunafiore.meisplayer.spotify.SpotifyApi
import com.nessunafiore.meisplayer.spotify.SpotifyAuth
import com.nessunafiore.meisplayer.spotify.SpotifyImporter
import com.nessunafiore.meisplayer.spotify.SpotifyPlaylist
import com.nessunafiore.meisplayer.spotify.SpotifyProblem
import com.nessunafiore.meisplayer.spotify.SpotifyState
import com.nessunafiore.meisplayer.spotify.spotifyProblem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** [appScope] mantiene viva la copia de una lista aunque se cierre la pantalla. */
class SpotifyViewModel(
    private val auth: SpotifyAuth,
    private val api: SpotifyApi,
    private val importer: SpotifyImporter,
    private val appScope: CoroutineScope,
    library: LibraryRepository,
) : ViewModel() {
    val connection = auth.state
    val progress = importer.progress
    val saved = library.playlists
    private val _lists = MutableStateFlow<Load<List<SpotifyPlaylist>>>(Load.Loading)
    val lists: StateFlow<Load<List<SpotifyPlaylist>>> = _lists.asStateFlow()
    private val _busyId = MutableStateFlow<String?>(null)
    val busyId: StateFlow<String?> = _busyId.asStateFlow()
    private val _queuedIds = MutableStateFlow<Set<String>>(emptySet())
    val queuedIds: StateFlow<Set<String>> = _queuedIds.asStateFlow()
    /** Por qué fallaron las listas. */
    var problem = SpotifyProblem.OTHER
        private set
    private var job: Job? = null

    fun loadLists() {
        job?.cancel()
        _lists.value = Load.Loading
        if (connection.value == SpotifyState.CONNECTED) job = viewModelScope.launch { _lists.value = load { reading { api.playlists() } } }
    }

    private suspend fun <T> reading(block: suspend () -> T): T =
        try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { problem = e.spotifyProblem(); throw e }

    /** Copia la lista a "Guardadas"; avisa con el resultado o con el motivo del fallo. */
    fun import(list: SpotifyPlaylist, onDone: (ImportResult?, SpotifyProblem) -> Unit) =
        importBatch(listOf(list), onDone)

    /** Importa varias listas en cola, una tras otra, sin permitir cargas paralelas. */
    fun importBatch(items: List<SpotifyPlaylist>, onEach: (ImportResult?, SpotifyProblem) -> Unit) {
        if (items.isEmpty() || importer.progress.value != null || _busyId.value != null) return
        appScope.launch(Dispatchers.Main) {
            try {
                items.forEachIndexed { index, list ->
                    _busyId.value = list.id
                    _queuedIds.value = items.drop(index + 1).map { it.id }.toSet()
                    val result = runCatching { importer.import(list) }
                    onEach(result.getOrNull(), result.exceptionOrNull()?.spotifyProblem() ?: SpotifyProblem.OTHER)
                }
            } finally {
                _busyId.value = null
                _queuedIds.value = emptySet()
            }
        }
    }

    /** Lo mismo con el enlace de una lista pública, sin claves. */
    fun import(link: String, onDone: (ImportResult?, SpotifyProblem) -> Unit) = bring(onDone) { importer.import(link) }

    private fun bring(onDone: (ImportResult?, SpotifyProblem) -> Unit, copy: suspend () -> ImportResult) {
        if (importer.progress.value != null || _busyId.value != null) return
        appScope.launch(Dispatchers.Main) {
            val result = runCatching { copy() }
            onDone(result.getOrNull(), result.exceptionOrNull()?.spotifyProblem() ?: SpotifyProblem.OTHER)
        }
    }

    /** Guarda el Client ID, si se escribió uno, y abre el navegador para aceptar. */
    fun connect(id: String = ""): Boolean {
        if (id.isNotBlank()) auth.saveClientId(id)
        return auth.authorize()
    }
    fun forget() { auth.forget() }
}
