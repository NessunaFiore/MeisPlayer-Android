package com.nessunafiore.meisplayer.core.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Hacia dónde se deslizó: -1 (arriba o izquierda), 1 (abajo o derecha) o 0 si fue poco o se devolvió. */
fun swipeWay(moved: Float, velocity: Float, distance: Float, fling: Float): Int = when {
    velocity <= -fling -> if (moved < 0) -1 else 0
    velocity >= fling -> if (moved > 0) 1 else 0
    moved <= -distance -> -1
    moved >= distance -> 1
    else -> 0
}

/** Desplazamiento que va con el dedo y, al soltar, vuelve a su sitio o completa el gesto. */
class Swipe(private val scope: CoroutineScope, private val distance: Float, private val fling: Float) {
    /** Lo que se ve movido. */
    var offset by mutableFloatStateOf(0f)
        private set
    /** Lo que recorrió el dedo en este gesto; [offset] puede venir de una animación a medias. */
    private var moved = 0f
    private var job: Job? = null
    private var due: (() -> Unit)? = null
    internal var width = 0f

    fun start() {
        job?.cancel()
        // Otro gesto antes de terminar la salida: el cambio pendiente se hace ya.
        due?.let { due = null; it(); offset = 0f }
        moved = 0f
    }

    fun drag(by: Float) { moved += by; offset += by }

    /** Suelta: dice hacia dónde fue el gesto y vuelve al centro. */
    fun release(velocity: Float): Int = way(velocity).also { settle() }

    fun way(velocity: Float) = swipeWay(moved, velocity, distance, fling)

    /** A su sitio sin animación, cuando lo que se movía deja de verse. */
    fun reset() { job?.cancel(); moved = 0f; offset = 0f }

    fun settle() {
        job?.cancel()
        moved = 0f
        job = scope.launch { animate(offset, 0f, animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { v, _ -> offset = v } }
    }

    /** Sale hacia [way], hace [action] y entra por el otro lado. */
    fun turn(way: Int, action: () -> Unit) {
        job?.cancel()
        moved = 0f
        due = action
        job = scope.launch {
            animate(offset, way * width, animationSpec = tween(130)) { v, _ -> offset = v }
            due = null
            action()
            offset = -way * width
            animate(offset, 0f, animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { v, _ -> offset = v }
        }
    }
}

@Composable
fun rememberSwipe(): Swipe {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    return remember(density) { with(density) { Swipe(scope, 64.dp.toPx(), 500.dp.toPx()) } }
}

/** Deslizar a los lados cambia de canción: a la izquierda, la siguiente; a la derecha, la anterior. */
fun Modifier.swipeTracks(swipe: Swipe, onNext: () -> Unit, onPrevious: () -> Unit): Modifier = composed {
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    onSizeChanged { swipe.width = it.width.toFloat() }.draggable(
        rememberDraggableState(swipe::drag), Orientation.Horizontal,
        onDragStarted = { swipe.start() },
        onDragStopped = { velocity ->
            when (swipe.way(velocity)) {
                -1 -> swipe.turn(-1) { next() }
                1 -> swipe.turn(1) { previous() }
                else -> swipe.settle()
            }
        },
    )
}

/** Deslizar en vertical; [onSwipe] recibe -1 (arriba) o 1 (abajo) cuando el gesto se completa. */
fun Modifier.swipeVertical(swipe: Swipe, onSwipe: (Int) -> Unit): Modifier = composed {
    val act by rememberUpdatedState(onSwipe)
    draggable(
        rememberDraggableState(swipe::drag), Orientation.Vertical,
        onDragStarted = { swipe.start() },
        onDragStopped = { velocity -> swipe.release(velocity).let { if (it != 0) act(it) } },
    )
}

/** Una lista que ya está arriba del todo y se sigue bajando mueve [swipe]; al soltar, [onDown]. */
class PullDown(private val swipe: Swipe, private val onDown: () -> Unit) : NestedScrollConnection {
    private var pulling = false

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!pulling || available.y >= 0) return Offset.Zero
        val by = available.y.coerceAtLeast(-swipe.offset.coerceAtLeast(0f))
        swipe.drag(by)
        return Offset(0f, by)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.Drag || available.y <= 0) return Offset.Zero
        if (!pulling) { pulling = true; swipe.start() }
        swipe.drag(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!pulling) return Velocity.Zero
        pulling = false
        if (swipe.release(available.y) > 0) onDown()
        return available
    }
}
