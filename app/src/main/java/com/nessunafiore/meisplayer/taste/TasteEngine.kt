package com.nessunafiore.meisplayer.taste

import com.nessunafiore.meisplayer.model.Track

/** Reglas de recomendación, sin red ni base de datos: géneros elegidos + lo que de verdad se escucha. */
object TasteEngine {
    val GENRES = listOf(
        "Latin", "Pop", "Rock", "Hip-Hop/Rap", "Electronic", "R&B/Soul", "Lo-Fi", "House",
        "Alternative", "Acoustic", "Jazz", "Metal", "Reggae", "Classical",
    )
    private val DEFAULTS = listOf("Latin", "Pop", "Rock")
    /** Un género elegido a mano pesa como cinco escuchas. */
    private const val CHOSEN_WEIGHT = 5
    private const val PER_ARTIST = 2

    fun topGenres(chosen: Set<String>, plays: Map<String, Int>, limit: Int = 3): List<String> {
        val scores = (chosen + plays.keys).associateWith { (plays[it] ?: 0) + if (it in chosen) CHOSEN_WEIGHT else 0 }
        val ranked = scores.entries.sortedByDescending { it.value }.map { it.key }
        return ranked.ifEmpty { DEFAULTS }.take(limit)
    }

    /** Intercala las listas; deja fuera lo ya escuchado y no repite más de dos canciones por artista. */
    fun mix(lists: List<List<Track>>, heard: Set<String>, limit: Int): List<Track> {
        val seen = HashSet(heard)
        val perArtist = HashMap<String, Int>()
        val out = ArrayList<Track>()
        for (i in 0 until (lists.maxOfOrNull { it.size } ?: 0)) for (list in lists) {
            val t = list.getOrNull(i) ?: continue
            if (out.size == limit) return out
            if ((perArtist[t.artist] ?: 0) >= PER_ARTIST || !seen.add(t.id)) continue
            perArtist[t.artist] = (perArtist[t.artist] ?: 0) + 1
            out.add(t)
        }
        return out
    }
}
