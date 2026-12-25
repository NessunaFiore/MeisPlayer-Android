package com.nessunafiore.meisplayer.core.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Escala suave mientras se mantiene pulsado (sensación táctil en botones y tarjetas). */
fun Modifier.pressScale(source: MutableInteractionSource, pressed: Float = 0.94f): Modifier = composed {
    val down by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (down) pressed else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press")
    graphicsLayer { scaleX = scale; scaleY = scale }
}

fun Modifier.pressScale(): Modifier = composed { pressScale(remember { MutableInteractionSource() }) }

/** Tres barras animadas: indica la canción que suena. */
@Composable
fun PlayingBars(color: Color, modifier: Modifier = Modifier, active: Boolean = true, size: Dp = 18.dp) {
    val t = rememberInfiniteTransition(label = "bars")
    val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    val b by t.animateFloat(1f, 0.3f, infiniteRepeatable(tween(430, easing = LinearEasing), RepeatMode.Reverse), label = "b")
    val c by t.animateFloat(0.4f, 0.9f, infiniteRepeatable(tween(610, easing = LinearEasing), RepeatMode.Reverse), label = "c")
    Canvas(modifier.size(size)) {
        val w = this.size.width / 5f
        val hs = if (active) listOf(a, b, c) else listOf(0.3f, 0.3f, 0.3f)
        hs.forEachIndexed { i, h ->
            val bar = this.size.height * h
            drawRoundRect(color, Offset(i * 2 * w, this.size.height - bar), Size(w, bar), CornerRadius(w / 2))
        }
    }
}
