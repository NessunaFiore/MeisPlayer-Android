package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.spotify.SpotifyState

/** Acceso a las listas de Spotify y desconexión. */
@Composable
fun SpotifySection(nav: NavState) {
    val g = LocalGraph.current
    val state by g.spotifyAuth.state.collectAsState()
    val connected = state == SpotifyState.CONNECTED
    SurfaceCard {
        Text("Spotify", style = MaterialTheme.typography.titleLarge, color = Meis.palette.text)
        Text(stringResource(if (connected) R.string.spotify_connected else R.string.spotify_settingsHint), color = if (connected) Meis.palette.success else Meis.palette.textMuted)
        FlowChips {
            PillButton(stringResource(if (connected) R.string.spotify_title else R.string.spotify_connect), { nav.push(Route.Spotify) }, icon = Icons.Rounded.QueueMusic, primary = true)
            if (connected) PillButton(stringResource(R.string.spotify_forget), { g.spotifyAuth.forget() })
        }
    }
}
