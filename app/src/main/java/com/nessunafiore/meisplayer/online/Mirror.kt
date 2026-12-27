package com.nessunafiore.meisplayer.online

import com.nessunafiore.meisplayer.player.Seen

sealed interface Change {
    /** Id en la cola de aquí. */
    data class Add(val local: String) : Change
    data class Remove(val id: String) : Change
    data class Move(val id: String, val before: String?) : Change
    data object Next : Change
    data object Previous : Change
    data class Jump(val id: String) : Change
    data object Play : Change
    data object Pause : Change
    data class Seek(val positionMs: Long) : Change
}

/**
 * Cómo quedó el reproductor la última vez que se copió la sala: comparándolo se sabe qué tocó el usuario.
 * [items] une el id en la sala con el de la cola de aquí. Mismas reglas que online/mirror.rs.
 */
data class Mirror(val items: List<Pair<String, String>> = emptyList(), val seen: Seen = Seen()) {
    private fun room(local: String?) = items.firstOrNull { it.second == local }?.first

    fun changes(now: Seen): List<Change> {
        // Tocar una canción reemplaza la cola de aquí; en una party solo la agrega.
        if (now.current != null && room(now.current) == null) return listOf(Change.Add(now.current))
        // Vaciar la cola de aquí no vacía la de todos.
        if (now.ids.isEmpty()) return emptyList()
        // Se quitan de una en una. Si faltan varias es que se puso una radio u otra lista.
        val gone = items.filter { it.second !in now.ids }.map { Change.Remove(it.first) }
        val removed = gone.takeIf { it.size == 1 }.orEmpty()
        val added = now.ids.filter { room(it) == null }.take(if (gone.size > 1) RADIO else BATCH).map { Change.Add(it) }
        if (removed.isNotEmpty() || added.isNotEmpty()) return removed + added
        if (now.ended && !seen.ended) return listOf(Change.Next)
        val moved = listOfNotNull(moved(now))
        if (now.current != seen.current) return moved + listOfNotNull(jumped(now))
        return moved + when {
            seen.playing != true && now.playing == true -> listOf(Change.Play)
            seen.playing == true && now.playing == false -> listOf(Change.Pause)
            now.seeks != seen.seeks -> listOf(Change.Seek(now.positionMs))
            else -> emptyList()
        }
    }

    /** Se mueve una cada vez: es la que, al quitarla, deja las dos listas iguales. */
    private fun moved(now: Seen): Change? {
        val before = items.map { it.second }
        if (before == now.ids) return null
        val index = now.ids.indices.firstOrNull { i -> before - now.ids[i] == now.ids - now.ids[i] } ?: return null
        return Change.Move(room(now.ids[index]) ?: return null, room(now.ids.getOrNull(index + 1)))
    }

    private fun jumped(now: Seen): Change? {
        val from = items.indexOfFirst { it.second == seen.current }
        val to = items.indexOfFirst { it.second == now.current }
        return when {
            to < 0 -> null
            from >= 0 && to == from + 1 -> Change.Next
            from >= 0 && to == from - 1 -> Change.Previous
            else -> Change.Jump(items[to].first)
        }
    }

    private companion object {
        /** Canciones de una lista que se mandan de una vez: las que caben en una sala. */
        const val BATCH = 200
        /** De una radio, que cambia toda la cola, solo las primeras. */
        const val RADIO = 15
    }
}
