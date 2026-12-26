package com.nessunafiore.meisplayer.feature.link

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space

/** PC y teléfono unidos por una línea: puntos que viajan mientras conecta y un visto al terminar. */
@Composable
fun LinkAnimation(connected: Boolean, label: String) {
    val p = Meis.palette
    val pop = remember { Animatable(1f) }
    LaunchedEffect(connected) {
        if (connected) { pop.snapTo(0.4f); pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = Space.s2), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s2)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            Icon(Icons.Rounded.Computer, null, Modifier.size(30.dp), tint = p.text)
            Line(connected, Modifier.weight(1f))
            Icon(if (connected) Icons.Rounded.CheckCircle else Icons.Rounded.Wifi, null, Modifier.size(30.dp).scale(pop.value), tint = p.accent)
            Line(connected, Modifier.weight(1f))
            Icon(Icons.Rounded.Smartphone, null, Modifier.size(30.dp), tint = p.text)
        }
        Text(label, color = if (connected) p.success else p.textMuted)
    }
}

@Composable
private fun Line(connected: Boolean, modifier: Modifier) {
    val p = Meis.palette
    val color by animateColorAsState(if (connected) p.accent else p.track, tween(400), label = "line")
    val step by rememberInfiniteTransition(label = "dots").animateFloat(0f, 1f, infiniteRepeatable(tween(1_200, easing = LinearEasing)), label = "dots")
    Canvas(modifier.height(12.dp)) {
        val y = size.height / 2
        drawLine(color, Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), StrokeCap.Round)
        if (!connected) repeat(3) { i ->
            val at = (step + i / 3f) % 1f
            // Aparecen y se desvanecen en los extremos.
            val alpha = (minOf(at, 1f - at) * 5f).coerceIn(0f, 1f)
            drawCircle(p.accent, 5.dp.toPx(), Offset(size.width * at, y), alpha)
        }
    }
}
