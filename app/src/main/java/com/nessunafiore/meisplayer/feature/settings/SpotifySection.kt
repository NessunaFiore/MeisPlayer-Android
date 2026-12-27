package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.feature.spotify.SpotifyProgress
import com.nessunafiore.meisplayer.feature.spotify.SpotifyViewModel
import com.nessunafiore.meisplayer.feature.spotify.text
import com.nessunafiore.meisplayer.spotify.SpotifyState

/** Cómo se leen las listas de Spotify, como en PC: por enlace, sin claves, o con la API y tu cuenta. */
@Composable
fun SpotifySection(nav: NavState) {
    val g = LocalGraph.current
    val vm = graphViewModel { SpotifyViewModel(spotifyAuth, spotifyApi, spotifyImporter, scope) }
    val state by vm.connection.collectAsState()
    val progress by vm.progress.collectAsState()
    val settings by g.settings.state.collectAsState()
    // Quien ya tenía sus claves sigue viéndolas.
    val api = settings.spotifyApi ?: (state != SpotifyState.NO_KEYS)
    SurfaceCard {
        Text("Spotify", style = MaterialTheme.typography.titleLarge, color = Meis.palette.text)
        ModeSelector(api) { on -> g.settings.update { it.copy(spotifyApi = on) } }
        Text(stringResource(if (api) R.string.spotify_apiHint else R.string.spotify_publicHint), color = Meis.palette.textMuted)
        progress?.let { SpotifyProgress(it) }
        AnimatedVisibility(!api) { PublicLink(vm, progress != null) }
        AnimatedVisibility(api) {
            if (state == SpotifyState.CONNECTED) Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
                Text(stringResource(R.string.spotify_connected), color = Meis.palette.success)
                FlowChips {
                    PillButton(stringResource(R.string.spotify_seeLists), { nav.push(Route.Spotify) }, icon = Icons.Rounded.QueueMusic, primary = true)
                    PillButton(stringResource(R.string.spotify_disconnect), { vm.forget() })
                }
            } else Keys(vm, state)
        }
    }
}

@Composable
private fun ModeSelector(api: Boolean, onChange: (Boolean) -> Unit) {
    val p = Meis.palette
    var open by remember { mutableStateOf(false) }
    val label: @Composable (Boolean) -> String = { stringResource(if (it) R.string.spotify_api else R.string.spotify_public) }
    Box {
        Row(
            Modifier.fillMaxWidth().clip(Radius.md).background(p.surfaceRaised).border(1.dp, p.border, Radius.md).clickable { open = true }.padding(horizontal = Space.s4, vertical = Space.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${stringResource(R.string.spotify_mode)}: ${label(api)}", color = p.text, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ExpandMore, null, tint = p.textMuted)
        }
        DropdownMenu(open, { open = false }, Modifier.background(p.surfaceRaised)) {
            for (option in listOf(false, true)) DropdownMenuItem({ Text(label(option), color = if (option == api) p.accent else p.text) }, { open = false; if (option != api) onChange(option) })
        }
    }
}

/** Sin claves: se pega el enlace de una lista pública. */
@Composable
private fun PublicLink(vm: SpotifyViewModel, busy: Boolean) {
    val toast = LocalToast.current
    val context = LocalContext.current
    var link by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        Notice(R.string.spotify_limit)
        OutlinedTextField(link, { link = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.spotify_link)) })
        PillButton(stringResource(R.string.playlists_import), {
            vm.import(link) { r, problem ->
                if (r != null) link = ""
                toast(r?.text(context) ?: context.getString(problem.text()))
            }
        }, icon = Icons.Rounded.PlaylistAdd, primary = true, enabled = !busy && link.isNotBlank())
    }
}

/** Lo que conviene saber antes de empezar. */
@Composable
private fun Notice(text: Int) {
    val p = Meis.palette
    Text(
        stringResource(text), color = p.text,
        modifier = Modifier.fillMaxWidth().clip(Radius.md).background(p.surfaceRaised).border(1.dp, p.accent, Radius.md).padding(horizontal = Space.s4, vertical = Space.s3),
    )
}

/** Client ID propio (cifrado) y permiso en el navegador, en un solo paso. */
@Composable
private fun Keys(vm: SpotifyViewModel, state: SpotifyState) {
    val toast = LocalToast.current
    val failed = stringResource(R.string.spotify_connectFailed)
    val saved = state == SpotifyState.KEYS_SAVED
    var clientId by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        Notice(R.string.spotify_premium)
        if (saved) Text(stringResource(R.string.spotify_keysSaved), color = Meis.palette.textMuted)
        else OutlinedTextField(
            clientId, { clientId = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.spotify_clientId)) },
            visualTransformation = PasswordVisualTransformation(),
        )
        FlowChips {
            PillButton(
                stringResource(if (saved) R.string.spotify_connect else R.string.spotify_saveKeys),
                { if (vm.connect(clientId)) clientId = "" else toast(failed) }, primary = true, enabled = saved || clientId.isNotBlank(),
            )
            if (saved) PillButton(stringResource(R.string.spotify_disconnect), { vm.forget() })
        }
        SpotifyGuide()
    }
}
