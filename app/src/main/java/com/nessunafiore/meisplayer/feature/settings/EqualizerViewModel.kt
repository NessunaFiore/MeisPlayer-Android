package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.player.EqualizerEngine

/** Ecualizador: ajustes hechos, bandas, graves y agudos. */
class EqualizerViewModel(private val engine: EqualizerEngine) : ViewModel() {
    val state = engine.state

    fun setEnabled(on: Boolean) = engine.setEnabled(on)
    fun setPreset(id: String) = engine.setPreset(id)
    fun setBand(index: Int, level: Int) = engine.setBand(index, level)
    fun setBass(value: Int) = engine.setBass(value)
    fun setTreble(value: Int) = engine.setTreble(value)
    fun reset() = engine.reset()
}

@Composable
fun equalizerViewModel() = graphViewModel { EqualizerViewModel(equalizer) }
