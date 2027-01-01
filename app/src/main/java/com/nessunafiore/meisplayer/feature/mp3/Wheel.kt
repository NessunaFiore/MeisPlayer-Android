package com.nessunafiore.meisplayer.feature.mp3

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.R
import kotlin.math.abs
import kotlin.math.atan2

enum class Side { CENTER, MENU, NEXT, PREVIOUS, PLAY }

/** Parte de la rueda donde se toca; [p] va de -1 a 1 desde el centro. */
fun sideOf(p: Offset): Side = when {
    p.getDistance() < 0.37f -> Side.CENTER
    abs(p.x) > abs(p.y) -> if (p.x > 0) Side.NEXT else Side.PREVIOUS
    else -> if (p.y > 0) Side.PLAY else Side.MENU
}

/** Convierte el giro del dedo en pasos de lista. */
class WheelTurn(private val degrees: Float = 15f) {
    private var left = 0f
    /** Lo girado desde que se apoyó el dedo; hasta cierto punto es solo un toque. */
    var total = 0f
        private set

    fun turn(from: Float, to: Float): Int {
        var d = to - from
        if (d > 180) d -= 360
        if (d < -180) d += 360
        total += d
        left += d
        val steps = (left / degrees).toInt()
        left -= steps * degrees
        return steps
    }
}

private const val HOLD_MS = 520L
private const val SLACK = 9f

private fun angleOf(p: Offset) = Math.toDegrees(atan2(p.y, p.x).toDouble()).toFloat()

/** Rueda: girar recorre, tocar pulsa y mantener avisa al empezar y al soltar. */
@Composable
fun Wheel(color: Mp3Color, onTurn: (Int) -> Unit, onPress: (Side) -> Unit, onHold: (Side, Boolean) -> Unit, modifier: Modifier = Modifier) {
    val turn by rememberUpdatedState(onTurn)
    val press by rememberUpdatedState(onPress)
    val hold by rememberUpdatedState(onHold)
    var finger by remember { mutableStateOf<Offset?>(null) }
    var down by remember { mutableStateOf<Side?>(null) }
    val edge = down != null && down != Side.CENTER
    val tiltX by animateFloatAsState(if (edge) -3.3f * (finger?.y ?: 0f) else 0f, tween(90), label = "inclina")
    val tiltY by animateFloatAsState(if (edge) 3.3f * (finger?.x ?: 0f) else 0f, tween(90), label = "ladea")
    val glow by animateFloatAsState(if (finger != null && down != Side.CENTER) 1f else 0f, tween(200), label = "dedo")
    val sunk by animateFloatAsState(if (down == Side.CENTER) 1f else 0f, tween(90), label = "centro")
    val name = stringResource(R.string.mp3_wheel)
    val labels = Side.entries.associateWith {
        stringResource(
            when (it) {
                Side.CENTER -> R.string.mp3_select; Side.MENU -> R.string.mp3_menu; Side.NEXT -> R.string.player_next
                Side.PREVIOUS -> R.string.player_previous; Side.PLAY -> R.string.player_play
            },
        )
    }
    val up = stringResource(R.string.mp3_up)
    val lower = stringResource(R.string.mp3_down)
    Box(
        modifier.size(266.dp)
            .semantics {
                contentDescription = name
                onClick(labels[Side.CENTER]) { press(Side.CENTER); true }
                customActions = listOf(CustomAccessibilityAction(up) { turn(-1); true }, CustomAccessibilityAction(lower) { turn(1); true }) +
                    Side.entries.drop(1).map { s -> CustomAccessibilityAction(labels.getValue(s)) { press(s); true } }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val first = awaitFirstDown()
                    val half = size.width / 2f
                    fun at(o: Offset) = Offset(o.x / half - 1, o.y / half - 1)
                    var p = at(first.position)
                    if (p.getDistance() > 1.04f) return@awaitEachGesture
                    first.consume()
                    val side = sideOf(p)
                    val wheel = WheelTurn()
                    var moving = false
                    var held = false
                    var released = false
                    val end = android.os.SystemClock.uptimeMillis() + HOLD_MS
                    finger = p
                    down = side
                    try {
                        while (true) {
                            val left = end - android.os.SystemClock.uptimeMillis()
                            val event = if (moving || held) awaitPointerEvent() else if (left <= 0) null else withTimeoutOrNull(left) { awaitPointerEvent() }
                            if (event == null) { held = true; down = null; hold(side, true); continue }
                            val change = event.changes.firstOrNull { it.id == first.id } ?: break
                            change.consume()
                            if (!change.pressed) { released = true; break }
                            val to = at(change.position)
                            if (side == Side.CENTER || held) { p = to; continue }
                            val steps = wheel.turn(angleOf(p), angleOf(to))
                            p = to
                            finger = to
                            if (!moving && abs(wheel.total) > SLACK) { moving = true; down = null }
                            if (moving && steps != 0) turn(steps)
                        }
                    } finally {
                        if (held) hold(side, false)
                        finger = null
                        down = null
                    }
                    if (released && !moving && !held) press(side)
                }
            }
            .graphicsLayer { rotationX = tiltX; rotationY = tiltY; cameraDistance = 9.7f * density },
    ) {
        Canvas(Modifier.fillMaxSize()) { drawWheel(color, finger, glow) }
        Canvas(Modifier.align(Alignment.Center).size(96.dp)) { drawCenter(color, sunk) }
        Text(
            stringResource(R.string.mp3_menu).uppercase(), Modifier.align(Alignment.TopCenter).padding(top = 30.dp),
            color = color.print, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp,
        )
    }
}
