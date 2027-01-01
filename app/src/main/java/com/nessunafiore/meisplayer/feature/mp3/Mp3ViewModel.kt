package com.nessunafiore.meisplayer.feature.mp3

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.settings.SettingsStore

/** Dónde se está en los menús y cómo se dejó el aparato. */
class Mp3ViewModel(private val store: SettingsStore) : ViewModel() {
    val settings = store.state
    val nav = Mp3Nav()

    fun paint(color: Mp3Color) = store.update { it.copy(mp3Color = color.key) }
    fun click(on: Boolean) = store.update { it.copy(mp3Click = on) }
}

@Composable
fun mp3ViewModel() = graphViewModel { Mp3ViewModel(settings) }
