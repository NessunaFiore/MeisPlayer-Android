package com.nessunafiore.meisplayer.party

import com.nessunafiore.meisplayer.model.Track

/** Quién está en la party, qué se ha buscado y quién pidió cada canción. Se usa desde varios hilos. */
class PartyRoom(private val now: () -> Long = System::currentTimeMillis) {
    private class Guest(val name: String, val seen: Long)

    private val guests = HashMap<String, Guest>()
    /** Resultados de búsqueda: solo se puede añadir lo que se encontró aquí. */
    private val found = HashMap<String, Track>()
    private val by = HashMap<String, String>()

    /** Anota que sigue aquí. Devuelve si cambió la lista de invitados. */
    @Synchronized fun greet(id: String, name: String): Boolean {
        if (id.isEmpty() || id.length > 32 || (id !in guests && guests.size >= GUESTS)) return false
        val clean = tidy(name)
        return guests.put(id, Guest(clean, now()))?.name != clean
    }

    /** Olvida a quien cerró la página. */
    @Synchronized fun sweep(): Boolean = guests.values.removeAll { now() - it.seen > AWAY_MS }

    @Synchronized fun names(): List<String> = guests.values.map { it.name }.sortedBy { it.lowercase() }

    @Synchronized fun remember(tracks: List<Track>) {
        if (found.size + tracks.size > FOUND) found.clear()
        tracks.associateByTo(found) { it.id }
    }

    @Synchronized fun found(id: String): Track? = found[id]
    @Synchronized fun asked(trackId: String, name: String) { by[trackId] = tidy(name) }
    @Synchronized fun askedBy(): Map<String, String> = HashMap(by)

    companion object {
        private const val GUESTS = 60
        private const val FOUND = 600
        private const val AWAY_MS = 20_000L
        /** Nombre corto y sin caracteres de control. */
        fun tidy(name: String) = name.filterNot(Char::isISOControl).take(24).trim()
    }
}
