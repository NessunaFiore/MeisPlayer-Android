package com.nessunafiore.meisplayer.feature.wrapped

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.core.ui.Cover

enum class BgMode { LAVA, BLUR, SOLID }

/** Tres estilos de fondo con transición suave: lámpara de lava animada, portada difuminada o color fijo. */
@Composable
fun WrappedBackground(mode: BgMode, coverUrl: String?, lavaColors: List<Color>, solidColor: Color) {
    val lavaAlpha by animateFloatAsState(if (mode == BgMode.LAVA) 1f else 0f, tween(600), label = "lava")
    val blurAlpha by animateFloatAsState(if (mode == BgMode.BLUR) 1f else 0f, tween(600), label = "blur")
    val solidAlpha by animateFloatAsState(if (mode == BgMode.SOLID) 1f else 0f, tween(600), label = "solid")

    Box(Modifier.fillMaxSize().background(Color(0xFF0D0A12))) {
        if (lavaAlpha > 0.01f) LavaCanvas(lavaColors, Modifier.fillMaxSize().alpha(lavaAlpha))
        if (blurAlpha > 0.01f) {
            Box(Modifier.fillMaxSize().alpha(blurAlpha)) {
                Cover(coverUrl, 600.dp, Modifier.fillMaxSize().blur(40.dp))
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color(0x88000000), Color(0x55000000), Color(0xC8000000))),
                    ),
                )
            }
        }
        if (solidAlpha > 0.01f) Box(Modifier.fillMaxSize().alpha(solidAlpha).background(solidColor))
    }
}

@Composable
fun LavaCanvas(colors: List<Color>, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "lava_inf")
    val t1 by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = EaseInOutSine), RepeatMode.Reverse), label = "t1")
    val t2 by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(11500, easing = EaseInOutSine), RepeatMode.Reverse), label = "t2")
    val t3 by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(13000, easing = EaseInOutSine), RepeatMode.Reverse), label = "t3")

    val c1 = colors.getOrElse(0) { Color(0xFFEC4899) }
    val c2 = colors.getOrElse(1) { Color(0xFF8B5CF6) }
    val c3 = colors.getOrElse(2) { Color(0xFFF43F5E) }

    Canvas(modifier) {
        drawRect(Color(0xFF0E0914))
        val r = size.minDimension * 0.65f
        val p1 = Offset(size.width * (0.18f + 0.55f * t1), size.height * (0.16f + 0.35f * t1))
        val p2 = Offset(size.width * (0.85f - 0.55f * t2), size.height * (0.78f - 0.35f * t2))
        val p3 = Offset(size.width * (0.25f + 0.45f * t3), size.height * (0.72f - 0.48f * t3))
        drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = 0.62f), Color.Transparent), p1, r), r, p1)
        drawCircle(Brush.radialGradient(listOf(c2.copy(alpha = 0.58f), Color.Transparent), p2, r), r, p2)
        drawCircle(Brush.radialGradient(listOf(c3.copy(alpha = 0.50f), Color.Transparent), p3, r * 0.9f), r * 0.9f, p3)
    }
}
