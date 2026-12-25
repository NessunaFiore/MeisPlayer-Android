package com.nessunafiore.meisplayer.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PlayButton
import com.nessunafiore.meisplayer.model.RepeatMode
import com.nessunafiore.meisplayer.player.PlayerUi

/** Aleatorio, anterior, reproducir/pausar, siguiente y repetir; activos en el color de acento. */
@Composable
fun TransportControls(ui: PlayerUi, modifier: Modifier = Modifier, compact: Boolean = false, tintAll: androidx.compose.ui.graphics.Color? = null) {
    val g = LocalGraph.current
    val p = Meis.palette
    val base = tintAll ?: p.text
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        if (!compact) IconBtn(Icons.Rounded.Shuffle, stringResource(R.string.player_shuffle), { g.player.setShuffle(!ui.shuffle) }, tint = if (ui.shuffle) p.accent else base)
        IconBtn(Icons.Rounded.SkipPrevious, stringResource(R.string.player_previous), { g.player.previous() }, tint = base, iconSize = 40.dp, size = 56.dp)
        PlayButton(
            if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            stringResource(if (ui.isPlaying) R.string.player_pause else R.string.player_play), { g.player.toggle() }, size = 76.dp,
        )
        IconBtn(Icons.Rounded.SkipNext, stringResource(R.string.player_next), { g.player.next() }, tint = base, iconSize = 40.dp, size = 56.dp)
        if (!compact) IconBtn(
            if (ui.repeat == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            stringResource(when (ui.repeat) { RepeatMode.OFF -> R.string.player_repeat_off; RepeatMode.ALL -> R.string.player_repeat_all; RepeatMode.ONE -> R.string.player_repeat_one }),
            { g.player.cycleRepeat() }, tint = if (ui.repeat != RepeatMode.OFF) p.accent else base,
        )
    }
}

