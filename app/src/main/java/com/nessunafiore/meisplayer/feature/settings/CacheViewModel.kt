package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.player.AudioCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Cuánto ocupa la caché de streaming. */
class CacheViewModel(private val cache: AudioCache) : ViewModel() {
    private val _used = MutableStateFlow(0L)
    val used: StateFlow<Long> = _used.asStateFlow()

    fun measure() { viewModelScope.launch(Dispatchers.IO) { _used.value = cache.usedBytes } }
    fun clear() { viewModelScope.launch(Dispatchers.IO) { cache.clear(); _used.value = cache.usedBytes } }
}

@Composable
fun cacheViewModel() = graphViewModel { CacheViewModel(audioCache) }
