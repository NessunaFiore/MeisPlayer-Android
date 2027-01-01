package com.nessunafiore.meisplayer.skin

import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.data.settings.Skin

/** Cambia entre la vista normal y los temas personalizados, que apagan lo que usa internet. */
class SkinSwitch(private val settings: SettingsStore, private val disconnect: () -> Unit, private val reconnect: () -> Unit) {
    fun wear(skin: Skin) {
        val before = settings.value.offline
        settings.update { it.copy(skin = skin) }
        val now = settings.value.offline
        if (now && !before) disconnect() else if (before && !now) reconnect()
    }
}
