package com.nessunafiore.meisplayer.core.ui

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
