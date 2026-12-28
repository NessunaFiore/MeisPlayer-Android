package com.nessunafiore.meisplayer.core.ui

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Ordenar filas arrastrando: la fila va con el dedo y la lista se desplaza sola en los bordes. Las primeras [fixed]
 * (lo escuchado y la que suena) no se mueven. [keys] son las claves de las filas en la lista.
 */
class DragOrder(private val list: LazyListState, private val scope: CoroutineScope, private val edge: Float) {
    var keys: List<String> = emptyList()
    var fixed = 1
    var onMove: (String, Int) -> Unit = { _, _ -> }
    /** El orden mientras se arrastra y hasta que llega el nuevo. */
    var order by mutableStateOf<List<String>?>(null)
        private set
    var held by mutableStateOf<String?>(null)
        private set
    private var top by mutableFloatStateOf(0f)
    private var job: Job? = null

    private fun row(key: String?): LazyListItemInfo? = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    /** Aunque el dedo se pase del borde, la fila se queda a la vista. */
    private fun shown(row: LazyListItemInfo): Float {
        val info = list.layoutInfo
        val first = info.viewportStartOffset.toFloat()
        return top.coerceIn(first, (info.viewportEndOffset - row.size).toFloat().coerceAtLeast(first))
    }

    fun shift(key: String): Float = if (key != held) 0f else row(key)?.let { shown(it) - it.offset } ?: 0f

    fun start(key: String) {
        val row = row(key) ?: return
        if (keys.indexOf(key) < fixed) return
        held = key; order = keys; top = row.offset.toFloat()
        job?.cancel()
        job = scope.launch { while (true) { withFrameNanos { }; step() } }
    }

    fun drag(by: Float) { if (held != null) top += by }

    private suspend fun step() {
        val key = held ?: return
        val now = order ?: return
        val at = now.indexOf(key)
        val row = row(key) ?: return
        val info = list.layoutInfo
        val over = minOf(0f, top - info.viewportStartOffset - edge) + maxOf(0f, top + row.size - info.viewportEndOffset + edge)
        if ((over < 0 && at > fixed) || (over > 0 && at < now.lastIndex)) list.scrollBy((over / 5).coerceIn(-edge / 4, edge / 4))
        val here = row(key) ?: return
        val middle = shown(here) + here.size / 2f
        val target = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key != key && middle >= it.offset && middle < it.offset + it.size } ?: return
        val to = now.indexOf(target.key)
        if (to < fixed) return
        val new = now.toMutableList().apply { add(to, removeAt(at)) }
        // La lista sigue a su primera fila visible: antes de cambiarlas se pone la que quedará en ese lugar.
        val base = here.index - at
        val first = list.firstVisibleItemIndex
        val old = new.getOrNull(first - base)?.let { now.indexOf(it) + base } ?: first
        if (old != first) list.scrollToItem(old, list.firstVisibleItemScrollOffset)
        order = new
    }

    fun drop(keep: Boolean) {
        val key = held ?: return
        job?.cancel()
        held = null
        val to = order?.indexOf(key) ?: -1
        if (!keep || to < fixed || to == keys.indexOf(key)) { order = null; return }
        onMove(key, to)
        // Se queda donde se soltó hasta que llegue el orden nuevo.
        job = scope.launch { delay(1_500); order = null }
    }

    /** La cola cambió: manda la nueva. */
    fun settle() { job?.cancel(); held = null; order = null }
}

@Composable
fun rememberDragOrder(list: LazyListState, keys: List<String>, fixed: Int, onMove: (String, Int) -> Unit): DragOrder {
    val scope = rememberCoroutineScope()
    val edge = with(LocalDensity.current) { 56.dp.toPx() }
    val drag = remember(list) { DragOrder(list, scope, edge) }
    drag.keys = keys
    drag.fixed = fixed
    drag.onMove = onMove
    LaunchedEffect(keys) { drag.settle() }
    return drag
}

/** La fila que se lleva el dedo va por encima de las demás. */
fun Modifier.dragged(drag: DragOrder, key: String): Modifier =
    zIndex(if (drag.held == key) 1f else 0f).graphicsLayer { translationY = drag.shift(key); shadowElevation = if (drag.held == key) 8.dp.toPx() else 0f }

fun Modifier.dragHandle(drag: DragOrder, key: String): Modifier = pointerInput(drag, key) {
    detectVerticalDragGestures(onDragStart = { drag.start(key) }, onDragEnd = { drag.drop(true) }, onDragCancel = { drag.drop(false) }) { change, by ->
        change.consume()
        drag.drag(by)
    }
}
