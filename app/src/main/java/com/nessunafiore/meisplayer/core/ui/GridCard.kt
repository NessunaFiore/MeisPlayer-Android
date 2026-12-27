package com.nessunafiore.meisplayer.core.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import androidx.compose.ui.unit.dp

/** Tarjeta de lista para cuadrículas: portada cuadrada al ancho disponible, nombre y detalle. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun GridCard(
    title: String, subtitle: String, cover: String?, onClick: () -> Unit, enabled: Boolean = true, badge: ImageVector? = null,
    onLong: (() -> Unit)? = null, onPlay: (() -> Unit)? = null,
) {
    val src = remember { MutableInteractionSource() }
    Column(Modifier.fillMaxWidth().pressScale(src).combinedClickable(src, null, enabled = enabled, onLongClick = onLong, onClick = onClick)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            Cover(cover, maxWidth, Modifier.shadow(8.dp, Radius.lg), Radius.lg)
            if (badge != null) Icon(badge, null, tint = Meis.palette.accent, modifier = Modifier.align(Alignment.TopEnd).padding(Space.s3).size(28.dp))
            if (onPlay != null) PlayBadge(onPlay, Modifier.align(Alignment.BottomEnd))
        }
        Ellipsis(title, Modifier.padding(top = Space.s2), bold = true)
        Ellipsis(subtitle, color = Meis.palette.textMuted)
    }
}
