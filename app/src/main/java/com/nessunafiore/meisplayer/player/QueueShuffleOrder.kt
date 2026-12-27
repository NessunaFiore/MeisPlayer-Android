package com.nessunafiore.meisplayer.player

import androidx.media3.common.C
import androidx.media3.exoplayer.source.ShuffleOrder
import kotlin.random.Random

/**
 * Orden aleatorio en el que lo añadido suena justo después de la canción tras la que se puso. El de Media3 lo coloca
 * al azar, también entre lo que ya sonó. [current] es el índice de la que suena.
 */
class QueueShuffleOrder(private val order: List<Int> = emptyList(), private val current: () -> Int) : ShuffleOrder {
    private val place = IntArray(order.size).also { p -> order.forEachIndexed { at, index -> p[index] = at } }

    private fun at(position: Int) = order.getOrNull(position) ?: C.INDEX_UNSET
    override fun getLength() = order.size
    override fun getNextIndex(index: Int) = at(place[index] + 1)
    override fun getPreviousIndex(index: Int) = at(place[index] - 1)
    override fun getLastIndex() = at(order.lastIndex)
    override fun getFirstIndex() = at(0)

    override fun cloneAndInsert(insertionIndex: Int, insertionCount: Int): ShuffleOrder {
        val new = List(insertionCount) { insertionIndex + it }
        if (order.isEmpty()) return QueueShuffleOrder(new.shuffled(Random), current)
        val moved = order.map { if (it >= insertionIndex) it + insertionCount else it }
        val before = place.getOrNull(insertionIndex - 1) ?: -1
        val playing = place.getOrNull(current()) ?: -1
        // Detrás de algo que ya sonó no llegaría a oírse: va al final.
        val to = if (before >= playing && before >= 0) before + 1 else order.size
        return QueueShuffleOrder(moved.take(to) + new + moved.drop(to), current)
    }

    override fun cloneAndRemove(indexFrom: Int, indexToExclusive: Int): ShuffleOrder =
        QueueShuffleOrder(order.filter { it !in indexFrom until indexToExclusive }.map { if (it >= indexToExclusive) it - (indexToExclusive - indexFrom) else it }, current)

    override fun cloneAndClear(): ShuffleOrder = QueueShuffleOrder(emptyList(), current)
}
