package com.nessunafiore.meisplayer.feature.cassette

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** La tapa y la cinta que hay dentro. Al cambiar de canción se abre, sale una, entra la otra y se cierra. */
class Lid(first: Track?) {
    var open by mutableStateOf(false)
    var ejected by mutableStateOf(false)
        private set
    var tape by mutableStateOf(first)
        private set

    suspend fun load(track: Track?) {
        if (tape?.id == track?.id) { tape = track; if (ejected) { ejected = false; open = false }; return }
        // La primera cinta ya está puesta al entrar.
        if (tape == null && !ejected) { tape = track; return }
        open = true
        delay(330)
        ejected = true
        delay(280)
        tape = track
        delay(40)
        ejected = false
        delay(330)
        open = false
    }
}

@Composable
fun rememberLid(track: Track?): Lid {
    val lid = remember { Lid(track) }
    LaunchedEffect(track) { lid.load(track) }
    return lid
}

private const val OPEN_ANGLE = -118f

/** Ventana de la grabadora: el hueco, el casete y la tapa de cristal, que se abre hacia delante por encima de todo. */
@Composable
fun DeckWindow(lid: Lid, progress: () -> Float, angle: () -> Float, modifier: Modifier = Modifier) {
    val art = LocalArt.current
    val open by animateFloatAsState(if (lid.open) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "tapa")
    val out by animateFloatAsState(if (lid.ejected) 1f else 0f, tween(260), label = "cinta")
    Box(
        modifier.size(360.dp, 238.dp)
            .clickable(remember { MutableInteractionSource() }, null, onClickLabel = stringResource(R.string.cassette_lid)) { lid.open = !lid.open }
            .drawBehind {
                val edge = 11.dp.toPx()
                drawImage(
                    art.window, dstOffset = IntOffset(-edge.roundToInt(), -edge.roundToInt()),
                    dstSize = IntSize((size.width + 2 * edge).roundToInt(), (size.height + 2 * edge).roundToInt()),
                )
            },
    ) {
        Tape(
            lid.tape?.coverUrl, lid.tape?.title ?: stringResource(R.string.player_nothing), lid.tape?.artist.orEmpty(), 302.dp,
            Modifier.offset(29.dp, 22.dp).graphicsLayer {
                translationY = -46.dp.toPx() * out
                scaleX = 1 + 0.09f * out; scaleY = scaleX
                rotationX = 12f * out
                alpha = 1 - out
            },
            progress, angle,
        )
        // Sombra que deja la tapa abierta sobre el aluminio.
        Canvas(Modifier.align(Alignment.BottomCenter).offset(y = 96.dp).size(340.dp, 96.dp).graphicsLayer { alpha = open }) {
            drawRoundRect(Brush.verticalGradient(listOf(Color(0x80000000), Color.Transparent)), cornerRadius = CornerRadius(12.dp.toPx()))
        }
        Glass({ open }, Modifier.offset(20.dp, 12.dp))
    }
}

@Composable
private fun Glass(open: () -> Float, modifier: Modifier) {
    val label = TextStyle(color = Color(0xFFF4F8FB), fontSize = 10.sp, lineHeight = 13.sp, shadow = Shadow(Color.Black, Offset(0f, 2f), 4f))
    Box(
        modifier.size(320.dp, 214.dp).graphicsLayer {
            rotationX = OPEN_ANGLE * open()
            transformOrigin = TransformOrigin(0.5f, 1f)
            cameraDistance = 23.6f * density
        },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val corner = CornerRadius(9.dp.toPx())
            drawRoundRect(lerp(Color(0x0DCFE6F0), Color(0x59DCEBF2), open()), cornerRadius = corner)
            // Reflejos en diagonal.
            val reach = Offset(size.width * 0.54f, size.width * 0.252f)
            val clear = Color.Transparent
            drawRoundRect(
                Brush.linearGradient(
                    0f to Color(0x38FFFFFF), 0.16f to Color(0x38FFFFFF), 0.165f to clear, 0.25f to clear, 0.255f to Color(0x1FFFFFFF),
                    0.33f to Color(0x1FFFFFFF), 0.335f to clear, 0.74f to clear, 0.745f to Color(0x17FFFFFF), 1f to Color(0x17FFFFFF),
                    start = center - reach, end = center + reach,
                ),
                cornerRadius = corner,
            )
            val line = 2.dp.toPx()
            drawRoundRect(Color(0x669FD3F0), cornerRadius = corner, style = Stroke(line * 2))
            drawRoundRect(Color(0xFFF4F8FB), Offset(line / 2, line / 2), Size(size.width - line, size.height - line), corner, Stroke(line))
        }
        Text(stringResource(R.string.cassette_stereo), Modifier.align(Alignment.TopCenter).padding(top = 5.dp), style = label)
        Text(stringResource(R.string.cassette_autoStop), Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp), style = label)
    }
}
