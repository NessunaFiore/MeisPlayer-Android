package com.nessunafiore.meisplayer.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space

/** Tarjeta para cuadrículas: portada al ancho disponible ([round]: redonda, para artistas), nombre y detalle. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GridCard(
    title: String, subtitle: String, cover: String?, onClick: () -> Unit, enabled: Boolean = true, badge: ImageVector? = null,
    onLong: (() -> Unit)? = null, onPlay: (() -> Unit)? = null, round: Boolean = false, playSize: Dp = 40.dp,
    icon: ImageVector = Icons.Rounded.MusicNote,
) {
    val src = remember { MutableInteractionSource() }
    val shape = if (round) Radius.full else Radius.lg
    Column(
        Modifier.fillMaxWidth().pressScale(src).combinedClickable(src, null, enabled = enabled, onLongClick = onLong, onClick = onClick),
        horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            Cover(cover, maxWidth, shape = shape, icon = icon)
            if (onPlay != null) PlayBadge(onPlay, Modifier.align(Alignment.BottomEnd), playSize)
        }
        Row(Modifier.padding(top = Space.s2), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
            if (badge != null) Icon(badge, null, tint = Meis.palette.accent, modifier = Modifier.size(14.dp))
            Ellipsis(title, bold = true)
        }
        Ellipsis(subtitle, color = Meis.palette.textMuted)
    }
}

/** Lo mismo que [GridCard] en una fila, del alto de [TrackRow]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListRow(
    title: String, subtitle: String, cover: String?, onClick: () -> Unit, modifier: Modifier = Modifier, badge: ImageVector? = null, onMore: (() -> Unit)? = null, round: Boolean = false,
    icon: ImageVector = Icons.Rounded.MusicNote, enabled: Boolean = true, trailing: (@Composable () -> Unit)? = null,
) {
    val p = Meis.palette
    Row(
        modifier.fillMaxWidth().height(64.dp).clip(Radius.md).combinedClickable(enabled = enabled, onLongClick = onMore, onClick = onClick).padding(horizontal = Space.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(cover, 52.dp, shape = if (round) Radius.full else Radius.md, icon = icon)
        Column(Modifier.weight(1f).padding(horizontal = Space.s3)) {
            Ellipsis(title, bold = true)
            Ellipsis(subtitle, color = p.textMuted)
        }
        if (badge != null) Icon(badge, null, tint = p.accent, modifier = Modifier.padding(horizontal = Space.s1).size(18.dp))
        trailing?.invoke()
        if (onMore != null) IconBtn(Icons.Rounded.MoreVert, stringResource(R.string.player_more), onMore, tint = p.textMuted, size = 36.dp, iconSize = 20.dp)
    }
}
