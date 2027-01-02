package com.nessunafiore.meisplayer.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space

/** Botón sobre la portada: reproduce la lista sin abrirla. */
@Composable
fun PlayBadge(onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val p = Meis.palette
    Box(modifier.padding(Space.s2).size(size).shadow(6.dp, Radius.full).clip(Radius.full).background(p.accent).clickable(onClick = onClick), Alignment.Center) {
        Icon(Icons.Rounded.PlayArrow, stringResource(R.string.player_play), tint = p.onAccent, modifier = Modifier.size(size * 0.6f))
    }
}
