package com.nessunafiore.meisplayer.feature.mp3

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.feature.skins.SkinPlayerViewModel
import com.nessunafiore.meisplayer.player.PlayerUi
import kotlin.math.abs
import kotlin.math.roundToInt

private val GLIDE = CubicBezierEasing(0.3f, 0f, 0.15f, 1f)

/** Las pantallas se empujan de lado: hacia la izquierda al entrar y hacia la derecha al volver. */
@Composable
fun Mp3Pages(vm: SkinPlayerViewModel, mp3: Mp3ViewModel, ui: PlayerUi, position: () -> Long, battery: Int, say: (String) -> Unit, onTap: (Int) -> Unit) {
    val nav = mp3.nav
    AnimatedContent(
        nav.here,
        transitionSpec = {
            val side = if (nav.forward) 1 else -1
            slideInHorizontally(tween(300, easing = GLIDE)) { it * side } togetherWith slideOutHorizontally(tween(300, easing = GLIDE)) { -it * side }
        },
        label = "pantalla",
    ) { stop ->
        val rows = rememberRows(stop.page, vm, mp3, say)
        Column(Modifier.fillMaxSize().background(Color.White)) {
            TitleBar(titleOf(stop.page), ui.isPlaying, battery)
            val empty = stringResource(if (stop.page == Page.Queue) R.string.queue_empty else R.string.mp3_empty)
            when (stop.page) {
                Page.Home, Page.Music, Page.Settings, Page.Colors -> Row {
                    Mp3List(rows, stop, 8, empty, Modifier.weight(0.54f), onTap)
                    Panorama(rows.getOrNull(stop.at)?.cover ?: ui.current?.coverUrl, Modifier.weight(0.46f).fillMaxHeight())
                }
                // La portada de lo que suena acompaña a las listas y a sus canciones.
                Page.Lists, is Page.OfList -> Row {
                    Mp3List(rows, stop, 8, empty, Modifier.weight(0.6f), onTap)
                    Panorama(ui.current?.coverUrl ?: rows.getOrNull(stop.at)?.tracks?.firstOrNull()?.coverUrl, Modifier.weight(0.4f).fillMaxHeight())
                }
                Page.Songs -> {
                    Covers(rows, stop.at)
                    Mp3List(rows, stop, 4, empty, onTap = onTap)
                }
                Page.Now -> NowPage(ui, nav.mode, position)
                else -> Mp3List(rows, stop, 8, empty, onTap = onTap)
            }
        }
    }
}

@Composable
private fun TitleBar(title: String, playing: Boolean, battery: Int) = Box(Modifier.fillMaxWidth().height(24.dp).background(Lcd.bar).zIndex(2f)) {
    Canvas(Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(11.dp, 12.dp)) {
        val u = 1.dp.toPx()
        if (playing) drawPath(Path().apply { moveTo(0f, 0f); lineTo(10 * u, 6 * u); lineTo(0f, 12 * u); close() }, Lcd.blue)
        else for (x in listOf(0f, 6f)) drawRect(Lcd.blue, Offset(x * u, 0f), Size(3 * u, 12 * u))
    }
    Text(title, Modifier.align(Alignment.Center).widthIn(max = 200.dp), style = Lcd.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Canvas(Modifier.align(Alignment.CenterEnd).padding(end = 6.dp).size(25.dp, 12.dp)) {
        val u = 1.dp.toPx()
        drawRect(Color.White, size = Size(22 * u, 12 * u))
        drawRect(Color(0xFF555555), Offset(u / 2, u / 2), Size(21 * u, 11 * u), style = Stroke(u))
        drawRect(Color(0xFF555555), Offset(22 * u, 3.5f * u), Size(2.5f * u, 5 * u))
        drawRect(if (battery <= 15) Color(0xFFD23B3B) else Color(0xFF5CB531), Offset(2 * u, 2 * u), Size(18 * u * battery / 100f, 8 * u))
        drawRect(Color(0x66FFFFFF), Offset(2 * u, 2 * u), Size(18 * u * battery / 100f, 3 * u))
    }
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.dp).background(Color(0xFF7F8690)))
}

/** Portada ampliada que se pasea despacio al lado del menú. */
@Composable
private fun Panorama(cover: String?, modifier: Modifier) = Box(modifier.clipToBounds().background(Color.Black), contentAlignment = Alignment.TopStart) {
    val walk by rememberInfiniteTransition(label = "paseo").animateFloat(0f, 1f, infiniteRepeatable(tween(15_000, easing = LinearEasing), RepeatMode.Reverse), label = "paseo")
    Mp3Art(
        cover,
        Modifier.align(Alignment.Center).requiredSize(255.dp).graphicsLayer {
            translationX = (48 - 96 * walk).dp.toPx(); translationY = (-10 + 20 * walk).dp.toPx()
            scaleX = 1 + 0.12f * walk; scaleY = scaleX
        },
    )
}

private const val SIDES = 5

/** Portadas de las canciones: la elegida de frente y las demás de lado, siguiendo a la rueda. */
@Composable
private fun Covers(rows: List<Row>, at: Int) {
    val spot = animateFloatAsState(at.toFloat(), spring(Spring.DampingRatioNoBouncy, 220f), label = "portadas")
    Box(Modifier.fillMaxWidth().height(108.dp).clipToBounds().background(Lcd.night)) {
        val near = spot.value.roundToInt()
        for (i in (near - SIDES).coerceAtLeast(0)..(near + SIDES).coerceAtMost(rows.lastIndex)) key(i) {
            Mp3Art(
                rows[i].cover,
                Modifier.align(Alignment.TopCenter).zIndex(SIDES - abs(i - spot.value)).offset(y = 14.dp).size(74.dp).graphicsLayer {
                    val far = i - spot.value
                    val turned = far.coerceIn(-1f, 1f)
                    val shrink = 1 - 0.1f * abs(turned)
                    translationX = (turned * 53 + (far - turned) * 21).dp.toPx()
                    rotationY = -66 * turned
                    scaleX = shrink; scaleY = shrink
                    cameraDistance = 7.2f * density
                }.reflected(),
            )
        }
    }
}
