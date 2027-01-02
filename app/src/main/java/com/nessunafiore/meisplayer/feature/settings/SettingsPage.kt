package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.ui.graphics.vector.ImageVector
import com.nessunafiore.meisplayer.R

/** Secciones de Configuración; cada una es una pantalla. */
enum class SettingsPage(@StringRes val title: Int, val icon: ImageVector) {
    APPEARANCE(R.string.settings_appearance, Icons.Rounded.Palette),
    /** Se abre desde Apariencia. */
    NAVIGATION(R.string.settings_navigation, Icons.Rounded.SpaceDashboard),
    LANGUAGE(R.string.settings_language, Icons.Rounded.Language),
    YOUTUBE(R.string.settings_youtube, Icons.Rounded.PlayCircle),
    SPOTIFY(R.string.settings_spotify, Icons.Rounded.QueueMusic),
    LINK(R.string.link_title, Icons.Rounded.Computer),
    PRIVACY(R.string.settings_privacy, Icons.Rounded.Lock),
    STORAGE(R.string.settings_storage, Icons.Rounded.Storage),
}
