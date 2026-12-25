package com.nessunafiore.meisplayer.feature.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.core.util.load
import com.nessunafiore.meisplayer.streaming.source.MusicCatalog
import com.nessunafiore.meisplayer.streaming.source.MusicCollection
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CollectionViewModel(private val catalog: MusicCatalog) : ViewModel() {
    private val _state = MutableStateFlow<Load<MusicCollection>>(Load.Loading)
    val state: StateFlow<Load<MusicCollection>> = _state.asStateFlow()
    private var job: Job? = null

    fun open(id: String, title: String) {
        job?.cancel()
        _state.value = Load.Loading
        job = viewModelScope.launch { _state.value = load { catalog.collection(id, title) } }
    }
}
