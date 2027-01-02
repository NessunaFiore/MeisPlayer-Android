package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.taste.TasteRepository

/** Lo que la app recuerda de lo que se escucha. */
class TasteViewModel(private val repository: TasteRepository, private val cleared: () -> Unit) : ViewModel() {
    val taste = repository.taste

    fun clear() { repository.clear(); cleared() }
}

@Composable
fun tasteViewModel() = graphViewModel { TasteViewModel(taste, sync::historyCleared) }
