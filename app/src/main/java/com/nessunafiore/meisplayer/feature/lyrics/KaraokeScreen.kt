package com.nessunafiore.meisplayer.feature.lyrics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.feature.player.playerViewModel

/** Pestaña Karaoke: la letra de lo que suena, a pantalla completa y con la barra de ajustes. */
@Composable
fun KaraokeScreen() {
    val player = playerViewModel()
    val ui by player.ui.collectAsState()
    Column(Modifier.fillMaxSize()) {
        PageTitle(stringResource(R.string.nav_lyrics))
        ui.current?.let { Ellipsis("${it.title} - ${it.artist}", Modifier.padding(horizontal = 16.dp), com.nessunafiore.meisplayer.core.theme.Meis.palette.textMuted) }
        LyricsPane(ui.current, showToolbar = true)
    }
}

