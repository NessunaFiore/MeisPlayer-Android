package com.nessunafiore.meisplayer.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.account.AccountRepository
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

/** Listas guardadas en el teléfono, caché sin conexión y las de la cuenta de YouTube. */
class PlaylistsViewModel(
    private val library: LibraryRepository,
    accounts: AccountRepository,
    private val yt: YtMusic,
    private val loadOfflineTracks: () -> List<Track>,
) : ViewModel() {
    val saved = library.playlists
    val account = accounts.state
    private val _remote = MutableStateFlow<Load<List<Card>>>(Load.Loading)
    val remote: StateFlow<Load<List<Card>>> = _remote.asStateFlow()
    private val _offline = MutableStateFlow<List<Track>>(emptyList())
    val offline: StateFlow<List<Track>> = _offline.asStateFlow()
    private var job: Job? = null

    fun loadOffline() {
        viewModelScope.launch(Dispatchers.IO) { _offline.value = loadOfflineTracks() }
    }

    fun loadRemote() {
        job?.cancel()
        _remote.value = Load.Loading
        if (account.value.connected) job = viewModelScope.launch { _remote.value = load { yt.accountPlaylists() } }
    }

    fun create(name: String) = library.createList(name)
}
