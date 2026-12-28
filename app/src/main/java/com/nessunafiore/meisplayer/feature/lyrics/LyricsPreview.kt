package com.nessunafiore.meisplayer.feature.lyrics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.lyrics.Lrc
import com.nessunafiore.meisplayer.model.Track

/** Vista previa de la letra bajo la portada: línea anterior, la activa y la siguiente. Al tocar se abre la letra completa. */
@Composable
fun LyricsPreview(track: Track, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val player = playerViewModel()
    val vm = graphViewModel { LyricsViewModel(lyrics) }
    val state by vm.state.collectAsState()
    LaunchedEffect(track.id) { vm.open(track) }
    val pos by player.position.collectAsState()
    val l = state.lyrics.takeIf { state.trackId == track.id }
    val synced = l != null && l.synced && l.lines.isNotEmpty()
    val offset = state.offsetMs
    val active by remember(l, offset) { derivedStateOf { if (l != null && synced) Lrc.activeIndex(l, pos, offset) else -1 } }
    fun line(i: Int) = l?.lines?.getOrNull(i)?.text?.ifBlank { "·" } ?: ""
    Column(modifier.fillMaxWidth().height(96.dp).clickable(onClick = onOpen).padding(horizontal = Space.s6), horizontalAlignment = Alignment.CenterHorizontally) {
        if (synced) {
            AnimatedContent(
                active, transitionSpec = { (slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(260))) togetherWith (slideOutVertically(tween(200)) { -it / 2 } + fadeOut(tween(200))) },
                label = "lyricPreview",
            ) { i ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row3(line(i - 1), Color.White.copy(alpha = 0.45f), 14, FontWeight.Medium)
                    Row3(if (i < 0) line(0) else line(i), Color.White, 19, FontWeight.Bold)
                    Row3(line(i + 1), Color.White.copy(alpha = 0.45f), 14, FontWeight.Medium)
                }
            }
        } else if (l != null && l.lines.isNotEmpty()) {
            Row3(l.lines.first().text, Color.White.copy(alpha = 0.7f), 15, FontWeight.Medium)
        }
    }
}

@Composable
private fun Row3(text: String, color: Color, size: Int, weight: FontWeight) {
    Text(text, color = color, fontSize = size.sp, fontWeight = weight, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
}
