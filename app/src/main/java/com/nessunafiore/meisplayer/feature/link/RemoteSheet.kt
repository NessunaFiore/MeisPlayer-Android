package com.nessunafiore.meisplayer.feature.link

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.PlayButton
import com.nessunafiore.meisplayer.core.ui.SeekBar
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.link.Action
import com.nessunafiore.meisplayer.link.LinkState
import kotlinx.coroutines.delay

/** Aviso sobre el mini reproductor cuando la PC está sonando; al tocarlo se controla. */
@Composable
fun RemoteStrip(onOpen: () -> Unit) {
    val state by linkViewModel().state.collectAsState()
    val track = state.playback.track
    val party = state.playback.party != null
    if (!state.online || (!party && (track == null || !state.playback.playing))) return
    val p = Meis.palette
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s1).clip(Radius.md).background(p.surfaceRaised)
            .clickable(onClick = onOpen).padding(horizontal = Space.s3, vertical = Space.s2),
        horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (party) Icons.Rounded.Celebration else Icons.Rounded.Computer, null, tint = p.accent)
        Ellipsis(if (party) stringResource(R.string.party_remote, state.pcName.orEmpty()) else stringResource(R.string.link_playingOn, state.pcName.orEmpty(), track?.title.orEmpty()), color = p.text)
    }
}

/** Lo que suena en la PC, con sus controles y el botón para pasar la música de un lado al otro. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteSheet(onDismiss: () -> Unit) {
    val player = playerViewModel()
    val link = linkViewModel()
    val state by link.state.collectAsState()
    val here by player.ui.collectAsState()
    val p = Meis.palette
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.surfaceRaised, shape = Radius.lg) {
        Column(
            Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = Space.s5).padding(bottom = Space.s5),
            verticalArrangement = Arrangement.spacedBy(Space.s3),
        ) {
            Text(stringResource(R.string.link_devices), style = MaterialTheme.typography.titleLarge, color = p.text)
            // Dónde está la música: donde suena o, si nada suena, donde hay algo puesto.
            val hereActive = here.isPlaying || here.loading
            val away = state.online && !hereActive && state.playback.track != null && (state.playback.playing || here.current == null)
            DeviceRow(Icons.Rounded.Smartphone, stringResource(R.string.link_thisPhone), stringResource(when {
                hereActive -> R.string.link_playing
                away -> R.string.link_moveHere
                here.current != null -> R.string.link_paused
                else -> R.string.link_idle
            }), selected = !away) { if (away) link.pull() }
            DeviceRow(Icons.Rounded.Computer, state.pcName.orEmpty(), stringResource(when {
                !state.online -> R.string.link_offline
                state.playback.playing -> R.string.link_playing
                away -> R.string.link_paused
                here.current != null -> R.string.link_moveHere
                else -> R.string.link_idle
            }), selected = away, enabled = state.online) { if (!away && here.current != null) link.push() }
            if (!state.online) { Text(stringResource(R.string.link_offlineHint), color = p.textMuted); return@Column }
            state.playback.party?.let { url ->
                val uri = LocalUriHandler.current
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.party_remote, state.pcName.orEmpty()), Modifier.weight(1f), color = p.text)
                    PillButton(stringResource(R.string.party_open), { runCatching { uri.openUri(url) } }, primary = true)
                }
            }
            if (state.playback.track != null) Now(state)
            if (state.upcoming.isNotEmpty()) {
                Text(stringResource(R.string.link_upcoming), style = MaterialTheme.typography.titleMedium, color = p.text)
                state.upcoming.take(20).forEachIndexed { i, t ->
                    Column(Modifier.fillMaxWidth().clickable { link.command(Action.JUMP, i.toDouble()) }.padding(vertical = Space.s1)) {
                        Ellipsis(t.title, color = p.text)
                        Ellipsis(t.artist, color = p.textMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceRow(icon: ImageVector, name: String, status: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val p = Meis.palette
    Row(
        Modifier.fillMaxWidth().clip(Radius.md).background(p.surface).border(1.dp, if (selected) p.accent else p.border, Radius.md)
            .selectable(selected, enabled, Role.RadioButton, onClick).padding(Space.s3),
        horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) p.accent else p.textMuted)
        Ellipsis(name, Modifier.weight(1f), color = if (enabled) p.text else p.textMuted, bold = selected)
        Text(status, color = p.textMuted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Now(state: LinkState) {
    val link = linkViewModel()
    val p = Meis.palette
    val playback = state.playback
    val track = playback.track ?: return
    val position by produceState(playback.positionMs, state.playback, state.at) {
        while (true) {
            value = playback.positionMs + if (playback.playing) System.currentTimeMillis() - state.at else 0
            delay(500)
        }
    }
    val active = playback.playing || playback.loading
    Row(verticalAlignment = Alignment.CenterVertically) {
        Cover(track.coverUrl, 56.dp)
        Column(Modifier.weight(1f).padding(horizontal = Space.s3)) {
            Ellipsis(track.title, color = p.text, bold = true)
            Ellipsis(track.artist, color = p.textMuted)
        }
        IconBtn(Icons.Rounded.SkipPrevious, stringResource(R.string.player_previous), { link.command(Action.PREVIOUS) }, tint = p.text)
        PlayButton(
            if (active) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (active) R.string.player_pause else R.string.player_play),
            { link.command(if (active) Action.PAUSE else Action.PLAY) }, size = 42.dp,
        )
        IconBtn(Icons.Rounded.SkipNext, stringResource(R.string.player_next), { link.command(Action.NEXT) }, tint = p.text)
    }
    SeekBar(position, playback.durationMs, { link.command(Action.SEEK, it.toDouble()) })
    var drag by remember { mutableStateOf<Float?>(null) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, stringResource(R.string.link_volume), tint = p.textMuted)
        Slider(
            drag ?: playback.volume.coerceIn(0f, 1f), { drag = it }, Modifier.weight(1f),
            onValueChangeFinished = { drag?.let { link.command(Action.VOLUME, it.toDouble()) }; drag = null },
            colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.track),
        )
    }
}
