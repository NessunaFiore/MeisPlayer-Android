package com.nessunafiore.meisplayer.feature.lyrics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.lyrics.Lyrics
import com.nessunafiore.meisplayer.lyrics.LyricsRepository
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LyricsState(val trackId: String? = null, val loading: Boolean = true, val lyrics: Lyrics? = null, val offsetMs: Long = 0)

/** Letra de la canción que suena; la comparten la vista previa y la pantalla completa. */
class LyricsViewModel(private val repository: LyricsRepository) : ViewModel() {
    private val _state = MutableStateFlow(LyricsState())
    val state: StateFlow<LyricsState> = _state.asStateFlow()
    private var job: Job? = null

    fun open(track: Track) {
        val now = _state.value
        if (now.trackId == track.id && (now.loading || now.lyrics != null)) return
        _state.value = LyricsState(track.id, offsetMs = repository.offsetOf(track))
        run(track) { repository.load(track) }
    }

    fun searchOnline(track: Track) {
        _state.update { it.copy(loading = true) }
        run(track) { repository.searchOnline(track) }
    }

    fun import(track: Track, text: String) = run(track) { repository.importText(track, text) }

    fun shift(track: Track, ms: Long) {
        val offset = _state.value.offsetMs + ms
        _state.update { it.copy(offsetMs = offset) }
        repository.saveOffset(track, offset)
    }

    private fun run(track: Track, find: suspend () -> Lyrics?) {
        job?.cancel()
        job = viewModelScope.launch {
            val found = find()
            _state.update { if (it.trackId == track.id) it.copy(loading = false, lyrics = found) else it }
        }
    }
}
