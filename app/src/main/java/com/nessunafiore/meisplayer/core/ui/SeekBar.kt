package com.nessunafiore.meisplayer.core.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.util.formatDuration

/** Barra de posición con tiempos a los lados; solo envía el seek al soltar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeekBar(positionMs: Long, durationMs: Long, onSeek: (Long) -> Unit, modifier: Modifier = Modifier, textColor: Color = Meis.palette.textMuted) {
    val p = Meis.palette
    var drag by remember { mutableStateOf<Float?>(null) }
    val max = durationMs.coerceAtLeast(1).toFloat()
    val shown = drag ?: positionMs.toFloat().coerceIn(0f, max)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(formatDuration(shown.toLong()), style = MaterialTheme.typography.bodySmall, color = textColor, modifier = Modifier.width(40.dp))
        Slider(
            value = shown, onValueChange = { drag = it }, valueRange = 0f..max,
            onValueChangeFinished = { drag?.let { onSeek(it.toLong()) }; drag = null },
            colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.track),
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
        )
        Text(formatDuration(durationMs), style = MaterialTheme.typography.bodySmall, color = textColor, modifier = Modifier.width(40.dp))
    }
}

/** Barra de posición fina para el reproductor: los tiempos solo aparecen mientras se arrastra. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThinSeekBar(positionMs: Long, durationMs: Long, onSeek: (Long) -> Unit, modifier: Modifier = Modifier, color: Color = Meis.palette.text) {
    val p = Meis.palette
    var drag by remember { mutableStateOf<Float?>(null) }
    val max = durationMs.coerceAtLeast(1).toFloat()
    val shown = drag ?: positionMs.toFloat().coerceIn(0f, max)
    val held = drag != null
    val thumb by animateDpAsState(if (held) 16.dp else 8.dp, label = "thumb")
    val times by animateFloatAsState(if (held) 1f else 0f, label = "times")
    Column(modifier.fillMaxWidth()) {
        // Ocupa su lugar siempre: al arrastrar no se mueve nada.
        Row(Modifier.fillMaxWidth().graphicsLayer { alpha = times }.then(if (held) Modifier else Modifier.clearAndSetSemantics { }), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(shown.toLong()), style = MaterialTheme.typography.bodySmall, color = color)
            Text(formatDuration(durationMs), style = MaterialTheme.typography.bodySmall, color = color)
        }
        Slider(
            value = shown, onValueChange = { drag = it }, valueRange = 0f..max,
            onValueChangeFinished = { drag?.let { onSeek(it.toLong()) }; drag = null },
            thumb = { Box(Modifier.size(16.dp), Alignment.Center) { Box(Modifier.size(thumb).background(p.accent, CircleShape)) } },
            track = {
                Canvas(Modifier.fillMaxWidth().height(3.dp)) {
                    val y = size.height / 2
                    drawLine(color.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), size.height, StrokeCap.Round)
                    drawLine(p.accent, Offset(0f, y), Offset(size.width * shown / max, y), size.height, StrokeCap.Round)
                }
            },
            modifier = Modifier.fillMaxWidth().height(32.dp),
        )
    }
}
