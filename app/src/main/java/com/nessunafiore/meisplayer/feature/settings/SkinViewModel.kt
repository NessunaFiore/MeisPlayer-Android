package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.data.settings.Skin
import com.nessunafiore.meisplayer.skin.SkinSwitch

class SkinViewModel(private val skins: SkinSwitch) : ViewModel() {
    /** La lista de temas, desplegada o no. */
    var open by mutableStateOf(false)

    fun wear(skin: Skin) = skins.wear(skin)
}
