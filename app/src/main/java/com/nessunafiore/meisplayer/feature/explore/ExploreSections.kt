package com.nessunafiore.meisplayer.feature.explore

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Sizes
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Chip
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.TrackRow
import com.nessunafiore.meisplayer.core.ui.pressScale
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.taste.TasteEngine

private val Edge = PaddingValues(horizontal = Space.s4)
private const val PICK_ROWS = 4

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
fun CardView(title: String, subtitle: String, cover: String?, size: Dp = Sizes.card, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Column(Modifier.width(size).pressScale(src).combinedClickable(src, null, onLongClick = onLong, onClick = onClick)) {
        Cover(cover, size, Modifier.shadow(8.dp, Radius.lg, ambientColor = Color.Black, spotColor = Color.Black), Radius.lg)
        Ellipsis(title, Modifier.padding(top = Space.s3), bold = true)
        Ellipsis(subtitle, color = Meis.palette.textMuted)
    }
}

/** Artista: retrato redondo con el nombre debajo. */
@Composable
fun ArtistView(name: String, cover: String?, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Column(Modifier.width(104.dp).pressScale(src).clickable(src, null, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Cover(cover, 104.dp, Modifier.shadow(6.dp, Radius.full), Radius.full)
        Text(name, color = Meis.palette.text, maxLines = 2, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = Space.s2))
    }
}

/** Selección rápida: columnas de cuatro canciones que se desplazan de lado. */
@Composable
fun QuickPicks(tracks: List<Track>, currentId: String?, onPlay: (Int) -> Unit, onMore: (Track) -> Unit) {
    val rows = minOf(PICK_ROWS, tracks.size)
    // Se deja asomar la columna siguiente para que se note que hay más.
    val width = (LocalConfiguration.current.screenWidthDp * 0.88f).dp
    LazyHorizontalGrid(GridCells.Fixed(rows), Modifier.fillMaxWidth().height(64.dp * rows), contentPadding = PaddingValues(horizontal = Space.s2)) {
        items(tracks, key = { it.id }) { t ->
            TrackRow(t, { onPlay(tracks.indexOf(t)) }, { onMore(t) }, Modifier.width(width), current = t.id == currentId, showDuration = false)
        }
    }
}

/** Géneros que le gustan al oyente; al tocarlos cambian las recomendaciones. */
@Composable
fun GenrePicker(chosen: Set<String>, onToggle: (String) -> Unit) {
    LazyRow(contentPadding = Edge, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
        items(TasteEngine.GENRES.size, key = { TasteEngine.GENRES[it] }) { i ->
            val g = TasteEngine.GENRES[i]
            val on = g in chosen
            Chip(genreName(g), on, { onToggle(g) }, leading = if (on) { { Icon(Icons.Rounded.Check, null, tint = Meis.palette.onSelected, modifier = Modifier.size(16.dp)) } } else null)
        }
    }
}

@Composable
fun genreName(genre: String): String = when (genre) {
    "Latin" -> stringResource(R.string.genre_latin)
    "Electronic" -> stringResource(R.string.genre_electronic)
    "Alternative" -> stringResource(R.string.genre_alternative)
    "Acoustic" -> stringResource(R.string.genre_acoustic)
    "Classical" -> stringResource(R.string.genre_classical)
    else -> genre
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
