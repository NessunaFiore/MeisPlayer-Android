package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.settings.Settings
import com.nessunafiore.meisplayer.data.settings.SettingsStore

/** Preferencias de la app. */
class SettingsViewModel(private val store: SettingsStore) : ViewModel() {
    val state = store.state

    fun update(change: (Settings) -> Settings) = store.update(change)
}

@Composable
fun settingsViewModel() = graphViewModel { SettingsViewModel(settings) }
