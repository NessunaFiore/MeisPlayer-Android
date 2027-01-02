package com.nessunafiore.meisplayer.feature.library

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.account.AccountRepository
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.core.util.load
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.Card
import com.nessunafiore.meisplayer.streaming.YtMusic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Crear playlists, la caché sin conexión y las playlists de la cuenta de YouTube. */
class PlaylistsViewModel(
    private val library: LibraryRepository,
    accounts: AccountRepository,
    private val yt: YtMusic,
    private val loadOfflineTracks: () -> List<Track>,
) : ViewModel() {
    val account = accounts.state
    private val _remote = MutableStateFlow<Load<List<Card>>>(Load.Loading)
    val remote: StateFlow<Load<List<Card>>> = _remote.asStateFlow()
    private val _offline = MutableStateFlow<List<Track>>(emptyList())
    val offline: StateFlow<List<Track>> = _offline.asStateFlow()
    private var job: Job? = null
    private var loadedFor: Any? = null
    private var loadedAt = 0L

    fun loadOffline() {
        viewModelScope.launch(Dispatchers.IO) { _offline.value = loadOfflineTracks() }
    }

    /** Las de la cuenta. Lo recién leído se reutiliza, salvo con [force] o si cambió el perfil. */
    fun loadRemote(force: Boolean = false) {
        val now = account.value
        if (!now.connected) { job?.cancel(); loadedFor = null; return }
        val key = now.profile?.id.orEmpty()
        val same = loadedFor == key
        val fresh = same && System.currentTimeMillis() - loadedAt < FRESH_MS && _remote.value != Load.Failed
        if (fresh && !force) return
        loadedFor = key; loadedAt = System.currentTimeMillis()
        job?.cancel()
        // Al actualizar, lo que ya se veía se queda hasta que llega lo nuevo.
        if (!same || _remote.value !is Load.Done) _remote.value = Load.Loading
        job = viewModelScope.launch { _remote.value = load { yt.accountPlaylists() } }
    }

    fun create(name: String) = library.createList(name)

    private companion object { const val FRESH_MS = 5 * 60_000L }
}

@Composable
fun playlistsViewModel() = graphViewModel { PlaylistsViewModel(library, account, yt, ::offlineCachedTracks) }
