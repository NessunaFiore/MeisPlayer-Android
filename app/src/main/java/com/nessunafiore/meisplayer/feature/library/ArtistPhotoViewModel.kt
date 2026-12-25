package com.nessunafiore.meisplayer.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.artists.ArtistPhotos
import com.nessunafiore.meisplayer.artists.ArtistResult
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.core.util.load
import com.nessunafiore.meisplayer.streaming.YtMusic
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ArtistPhotoViewModel(private val yt: YtMusic, private val photos: ArtistPhotos) : ViewModel() {
    private val _results = MutableStateFlow<Load<List<ArtistResult>>>(Load.Loading)
    val results: StateFlow<Load<List<ArtistResult>>> = _results.asStateFlow()
    private var job: Job? = null

    fun search(query: String) {
        job?.cancel()
        if (query.isBlank()) { _results.value = Load.Done(emptyList()); return }
        _results.value = Load.Loading
        job = viewModelScope.launch {
            delay(400)
            _results.value = load { yt.searchArtists(query).filter { it.photo != null } }
        }
    }

    fun choose(artist: String, photo: String) { photos.choose(artist, photo) }
}
