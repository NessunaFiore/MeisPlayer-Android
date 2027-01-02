package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.storage.StorageMeter
import com.nessunafiore.meisplayer.data.storage.StorageUse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Cuánto ocupa la app; nulo mientras se mide. */
class StorageViewModel(private val meter: () -> StorageMeter) : ViewModel() {
    private val _use = MutableStateFlow<StorageUse?>(null)
    val use: StateFlow<StorageUse?> = _use.asStateFlow()

    fun measure() { viewModelScope.launch(Dispatchers.IO) { _use.value = meter().measure() } }
    fun clear() { viewModelScope.launch(Dispatchers.IO) { meter().run { clearCache(); _use.value = measure() } } }
}

@Composable
fun storageViewModel() = graphViewModel { StorageViewModel { storage } }
