package com.nessunafiore.meisplayer.player

import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Canciones parecidas que sonarán al terminar la cola. */
data class Suggested(
    /** Última de la cola para la que se buscaron. */
    val seed: String? = null,
    val tracks: List<Track> = emptyList(),
    /** Suena la última: ya esperan en el reproductor, detrás de ella. */
    val waiting: Boolean = false,
    /** No había nada nuevo: son canciones que ya están en la cola. */
    val again: Boolean = false,
) {
    /** Dónde está cada una en el reproductor, entre las que vienen ([next]). */
    fun places(next: List<Int>, idAt: (Int) -> String?): Map<String, Int> {
        if (!waiting) return emptyMap()
        val ids = tracks.mapTo(HashSet()) { it.id }
        // Si además se añadió a mano, la propuesta es la de más atrás.
        return next.mapNotNull { i -> idAt(i)?.takeIf(ids::contains)?.let { it to i } }.toMap()
    }

    companion object {
        private const val SIZE = 30

        /** Las que no están en la cola; si ya sonaron todas, se repiten salvo la última. */
        fun pick(found: List<Track>, queue: Set<String>, seed: String): Suggested {
            val others = found.filter { it.id != seed }.distinctBy { it.id }
            val fresh = others.filter { it.id !in queue }
            return Suggested(seed, fresh.ifEmpty { others }.take(SIZE), again = fresh.isEmpty())
        }
    }
}

/** Las propuestas que se ven bajo la cola. Se cambian desde el hilo principal. */
class Suggestions {
    private val _state = MutableStateFlow(Suggested())
    val state: StateFlow<Suggested> = _state.asStateFlow()
    val value get() = _state.value

    fun set(next: Suggested) { _state.value = next }
    fun remove(trackId: String) {
        val current = _state.value
        val next = current.tracks.filterNot { it.id == trackId }
        if (next.size != current.tracks.size) _state.value = current.copy(tracks = next)
    }
    fun clear() = set(Suggested())
}
