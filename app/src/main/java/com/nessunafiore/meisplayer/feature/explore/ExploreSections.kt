package com.nessunafiore.meisplayer.feature.explore

import com.nessunafiore.meisplayer.core.ui.PlayBadge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Sizes
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.pressScale
import com.nessunafiore.meisplayer.streaming.InnerTubeParser

private val Edge = PaddingValues(horizontal = Space.s4)

/** Título de sección con una acción opcional a la derecha. */
@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    val p = Meis.palette
    Row(Modifier.fillMaxWidth().padding(start = Space.s4, end = Space.s2, top = Space.s5, bottom = Space.s2), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = p.text, maxLines = 1, modifier = Modifier.weight(1f))
        if (action != null) Row(
            Modifier.clip(Radius.full).clickable(onClick = onAction).padding(horizontal = Space.s3, vertical = Space.s2),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s1),
        ) {
            Icon(Icons.Rounded.PlayArrow, null, tint = p.accent, modifier = Modifier.size(18.dp))
            Text(action, color = p.accent, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** Fila horizontal; el contenido usa la DSL de LazyRow. */
@Composable
fun Carousel(content: LazyListScope.() -> Unit) =
    LazyRow(contentPadding = Edge, horizontalArrangement = Arrangement.spacedBy(Space.s3), content = content)

/** Tarjeta; al mantenerla presionada abre el menú de la canción, si lo tiene. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CardView(title: String, subtitle: String, cover: String?, size: Dp = Sizes.card, kind: CardKind? = null, onLong: (() -> Unit)? = null, onPlay: (() -> Unit)? = null, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Column(Modifier.width(size).pressScale(src).combinedClickable(src, null, onLongClick = onLong, onClick = onClick)) {
        Box {
            Behind(kind, size, cover)
            Cover(cover, size, Modifier.shadow(8.dp, Radius.lg, ambientColor = Color.Black, spotColor = Color.Black), Radius.lg)
            if (onPlay != null) PlayBadge(onPlay, Modifier.align(Alignment.BottomEnd))
        }
        Ellipsis(title, Modifier.padding(top = Space.s3), bold = true)
        // La forma ya dice qué es: no hace falta escribirlo.
        Ellipsis(InnerTubeParser.withoutKind(subtitle), color = Meis.palette.textMuted)
    }
}

/** Artista: retrato redondo con el nombre debajo. */
@Composable
fun ArtistView(name: String, cover: String?, size: Dp = 104.dp, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Column(Modifier.width(size).pressScale(src).clickable(src, null, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Cover(cover, size, Modifier.shadow(6.dp, Radius.full), Radius.full)
        Text(name, color = Meis.palette.text, maxLines = 2, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = Space.s2))
    }
}

/** Silueta de una fila de tarjetas mientras llega el contenido. */
@Composable
fun CarouselSkeleton() {
    val alpha by rememberInfiniteTransition(label = "skeleton").animateFloat(0.45f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a")
    val color = Meis.palette.surfaceRaised
    Column(Modifier.alpha(alpha).padding(top = Space.s5)) {
        Box(Modifier.padding(horizontal = Space.s4, vertical = Space.s2).size(150.dp, 20.dp).clip(Radius.sm).background(color))
        LazyRow(contentPadding = Edge, horizontalArrangement = Arrangement.spacedBy(Space.s3), userScrollEnabled = false) {
            items(3) {
                Column {
                    Box(Modifier.size(Sizes.card).clip(Radius.lg).background(color))
                    Box(Modifier.padding(top = Space.s3).size(110.dp, 14.dp).clip(Radius.sm).background(color))
                }
            }
        }
    }
}
