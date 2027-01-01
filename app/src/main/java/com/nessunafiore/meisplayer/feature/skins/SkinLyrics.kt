package com.nessunafiore.meisplayer.feature.skins

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.feature.lyrics.LyricsState
import com.nessunafiore.meisplayer.feature.lyrics.LyricsViewModel
import com.nessunafiore.meisplayer.lyrics.Lrc
import com.nessunafiore.meisplayer.lyrics.Lyrics
import com.nessunafiore.meisplayer.model.Track

/** La letra de la canción, con la línea que suena en el centro y los estilos de cada tema. */
@Composable
fun SkinLyrics(track: Track, position: () -> Long, now: TextStyle, rest: TextStyle, modifier: Modifier = Modifier) {
    val vm = graphViewModel { LyricsViewModel(lyrics) }
    val shown by vm.state.collectAsState()
    val state = if (shown.trackId == track.id) shown else LyricsState()
    LaunchedEffect(track.id) { vm.open(track) }
    val lyrics = state.lyrics
    when {
        // Mientras se busca queda vacío, sin barras de carga.
        state.loading -> Box(modifier)
        lyrics == null || lyrics.lines.isEmpty() -> Box(modifier, contentAlignment = Alignment.Center) { Line(stringResource(R.string.lyrics_notFound), rest) }
        else -> Lines(lyrics, state.offsetMs, position, now, rest, modifier)
    }
}

@Composable
private fun Lines(lyrics: Lyrics, offsetMs: Long, position: () -> Long, now: TextStyle, rest: TextStyle, modifier: Modifier) {
    val active by remember(lyrics, offsetMs) { derivedStateOf { Lrc.activeIndex(lyrics, position(), offsetMs) } }
    BoxWithConstraints(modifier.fadeEdges()) {
        val middle = (maxHeight - 30.dp).coerceAtLeast(0.dp) / 2
        // Con este margen, la línea que queda arriba del todo cae justo en el centro.
        val list = rememberLazyListState(active.coerceAtLeast(0))
        LaunchedEffect(active) { if (active >= 0) list.animateScrollToItem(active) }
        LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(vertical = if (lyrics.synced) middle else 12.dp)) {
            itemsIndexed(lyrics.lines) { i, line -> Line(line.text.ifBlank { "..." }, if (i == active) now else rest) }
        }
    }
}

@Composable
private fun Line(text: String, style: TextStyle) =
    Text(text, Modifier.fillMaxWidth().padding(vertical = 3.dp), style = style, lineHeight = 24.sp, textAlign = TextAlign.Center)

private fun Modifier.fadeEdges() = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.2f to Color.Black, 0.8f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
}
