package com.nessunafiore.meisplayer.feature.mp3

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.util.formatDuration
import com.nessunafiore.meisplayer.feature.skins.SkinLyrics
import com.nessunafiore.meisplayer.player.PlayerUi

private val LINE_NOW = Lcd.text.copy(color = Color(0xFF14599F), fontSize = 17.sp)
private val LINE_REST = Lcd.text.copy(color = Color(0xFF6C727A))

/** «Sonando ahora»: datos, letra o portada grande, siempre con la barra abajo. */
@Composable
fun NowPage(ui: PlayerUi, mode: NowMode, position: () -> Long) = Box(Modifier.fillMaxSize()) {
    val track = ui.current
    when {
        track == null -> Text(stringResource(R.string.player_nothing), Modifier.align(Alignment.Center).padding(bottom = 30.dp), style = Lcd.text, color = Lcd.soft)
        mode == NowMode.COVER -> Mp3Art(track.coverUrl, Modifier.fillMaxSize())
        mode == NowMode.LYRICS -> SkinLyrics(track, position, LINE_NOW, LINE_REST, Modifier.fillMaxSize().padding(bottom = 40.dp, start = 10.dp, end = 10.dp))
        else -> {
            Mp3Art(
                track.coverUrl,
                Modifier.offset(12.dp, 12.dp).size(118.dp).graphicsLayer { rotationY = 17f; cameraDistance = 5.8f * density }.reflected(Color.White, 0.3f),
            )
            Column(Modifier.padding(start = 142.dp, end = 8.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(track.title, style = Lcd.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(track.artist, style = Lcd.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Info(track.album)
                Info(stringResource(R.string.mp3_place, ui.index + 1, ui.queue.size), Modifier.padding(top = 8.dp))
                if (ui.shuffle) Info(stringResource(R.string.player_shuffle))
            }
        }
    }
    if (track != null) Progress(position, ui.durationMs, mode == NowMode.SCRUB, Modifier.align(Alignment.BottomCenter).background(Color(if (mode == NowMode.COVER) 0xDDFFFFFF else 0x00FFFFFF)))
}

@Composable
private fun Info(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = Lcd.small, color = Lcd.soft, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)

@Composable
private fun Progress(position: () -> Long, durationMs: Long, seeking: Boolean, modifier: Modifier) {
    val at by rememberUpdatedState(position)
    val now by remember { derivedStateOf { formatDuration(at()) } }
    val left by remember(durationMs) { derivedStateOf { "-" + formatDuration((durationMs - at()).coerceAtLeast(0)) } }
    Column(modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 5.dp)) {
        Canvas(Modifier.fillMaxWidth().height(11.dp)) {
            val share = if (durationMs > 0) (at().toFloat() / durationMs).coerceIn(0f, 1f) else 0f
            val round = CornerRadius(size.height / 2)
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFB9BFC8), Color(0xFFF1F3F5))), cornerRadius = round)
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0xFF9FD2FA), Color(0xFF3C8FE0), Color(0xFF2172C6))), size = Size(size.width * share, size.height), cornerRadius = round, alpha = if (seeking) 0.45f else 1f,
            )
            drawRoundRect(Color(0xFF868D97), cornerRadius = round, style = Stroke(1.dp.toPx()))
            if (seeking) {
                val side = 10.dp.toPx()
                val mark = Offset(size.width * share, size.height / 2)
                rotate(45f, mark) {
                    val corner = mark - Offset(side / 2, side / 2)
                    drawRect(Brush.linearGradient(listOf(Color.White, Color(0xFF2C78C4)), corner, corner + Offset(side, side)), corner, Size(side, side))
                    drawRect(Color(0xFF124A84), corner, Size(side, side), style = Stroke(1.dp.toPx()))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(now, style = Lcd.small)
            Text(left, style = Lcd.small)
        }
    }
}
