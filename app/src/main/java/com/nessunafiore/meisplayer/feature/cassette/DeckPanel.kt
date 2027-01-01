package com.nessunafiore.meisplayer.feature.cassette

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.util.formatDuration
import com.nessunafiore.meisplayer.feature.skins.SkinLyrics
import com.nessunafiore.meisplayer.model.Track

private val LINE_NOW = Deck.engraved.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold)
private val LINE_REST = Deck.engraved.copy(color = Deck.soft, fontSize = 15.sp, fontWeight = FontWeight.Medium)

/** Título, altavoz (o la letra en su sitio) y la barra de la canción, grabados en el aluminio. */
@Composable
fun DeckPanel(track: Track?, position: () -> Long, durationMs: Long, lyrics: Boolean, onSpeaker: () -> Unit, onSeek: (Float) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp)) {
        Text(
            track?.title ?: stringResource(R.string.player_nothing), style = Deck.engraved, fontSize = 18.sp, lineHeight = 24.sp,
            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        val from = listOfNotNull(track?.artist, track?.album).filter { it.isNotBlank() }.joinToString(" · ")
        Text(from, style = Deck.engraved, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp)
                .clickable(remember { MutableInteractionSource() }, null, onClickLabel = stringResource(R.string.player_lyrics), onClick = onSpeaker),
        ) {
            if (lyrics && track != null) SkinLyrics(track, position, LINE_NOW, LINE_REST, Modifier.fillMaxSize()) else Speaker(Modifier.fillMaxSize())
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val now by remember { derivedStateOf { formatDuration(position()) } }
            Time(now, TextAlign.Start)
            TapeSlider({ if (durationMs > 0) position().toFloat() / durationMs else 0f }, onSeek, Modifier.weight(1f))
            Time(formatDuration(durationMs), TextAlign.End)
        }
    }
}

@Composable
private fun Time(text: String, align: TextAlign) =
    Text(text, Modifier.widthIn(min = 36.dp), style = Deck.engraved, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = align, maxLines = 1)

/** Agujeros del altavoz: oscuros por dentro y con un filo de luz abajo. */
@Composable
private fun Speaker(modifier: Modifier) = Canvas(modifier) {
    val step = 10.dp.toPx()
    val columns = (size.width / step).toInt()
    val rows = (size.height / step).toInt()
    val start = Offset((size.width - (columns - 1) * step) / 2, (size.height - (rows - 1) * step) / 2)
    for (y in 0 until rows) for (x in 0 until columns) {
        val at = start + Offset(x * step, y * step)
        drawCircle(Color(0x80FFFFFF), 2.4.dp.toPx(), at + Offset(0f, 0.8.dp.toPx()))
        drawCircle(Color(0xFF1B1D1F), 2.3.dp.toPx(), at)
        drawCircle(Color(0xFF08090A), 1.7.dp.toPx(), at - Offset(0f, 0.3.dp.toPx()))
    }
}

/** Ranura con mando metálico; se puede tocar o arrastrar. */
@Composable
private fun TapeSlider(share: () -> Float, onSeek: (Float) -> Unit, modifier: Modifier) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(onSeek)
    val label = stringResource(R.string.player_seek)
    val current by rememberUpdatedState(share)
    val percent by remember { derivedStateOf { (current().coerceIn(0f, 1f) * 100).toInt() } }
    Canvas(
        modifier.height(34.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(percent / 100f, 0f..1f)
                setProgress { seek(it.coerceIn(0f, 1f)); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    fun at(x: Float) = (x / size.width).coerceIn(0f, 1f)
                    dragged = at(down.position.x)
                    down.consume()
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            dragged = at(change.position.x)
                            change.consume()
                            if (!change.pressed) { dragged?.let(seek); break }
                        }
                    } finally { dragged = null }
                }
            },
    ) { groove((dragged ?: share()).coerceIn(0f, 1f)) }
}

private fun DrawScope.groove(share: Float) {
    val tall = 7.dp.toPx()
    val top = (size.height - tall) / 2
    val round = CornerRadius(tall / 2)
    drawRoundRect(Color(0x55FFFFFF), Offset(0f, top + 1.dp.toPx()), Size(size.width, tall), round)
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF0C0D0E), Color(0xFF2B2D30)), top, top + tall), Offset(0f, top), Size(size.width, tall), round)
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFA3222A), Color(0xFF7C1820)), top, top + tall), Offset(0f, top), Size(size.width * share, tall), round)
    val grip = Size(13.dp.toPx(), 22.dp.toPx())
    val at = Offset((size.width - grip.width) * share, (size.height - grip.height) / 2)
    val corner = CornerRadius(3.dp.toPx())
    drawRoundRect(Color(0x66000000), at + Offset(0f, 1.5.dp.toPx()), grip, corner)
    drawRoundRect(
        Brush.horizontalGradient(
            0f to Color(0xFF1B1C1E), 0.45f to Color(0xFF47494C), 0.46f to Color(0xFFD9D9D6), 0.54f to Color(0xFFD9D9D6), 0.55f to Color(0xFF47494C), 1f to Color(0xFF1B1C1E),
            startX = at.x, endX = at.x + grip.width,
        ),
        at, grip, corner,
    )
}
