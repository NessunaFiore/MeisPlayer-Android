package com.nessunafiore.meisplayer.streaming

import com.nessunafiore.meisplayer.core.util.normalize
import com.nessunafiore.meisplayer.model.Track
import kotlin.math.abs

/** Elige en YouTube Music la mejor coincidencia de una canción conocida: título, artista y duración (±6 s). */
object Matcher {
    private const val DURATION_TOLERANCE_MS = 6_000L
    private const val MIN_SCORE = 0.55

    fun best(title: String, artist: String, durationMs: Long, candidates: List<Track>): Track? =
        candidates.map { it to score(title, artist, durationMs, it) }
            .filter { it.second >= MIN_SCORE }.maxByOrNull { it.second }?.first

    fun score(title: String, artist: String, durationMs: Long, c: Track): Double {
        val t = tokens(title); val ct = tokens(c.title)
        val titleScore = if (t.isEmpty() || ct.isEmpty()) 0.0 else t.intersect(ct).size.toDouble() / t.union(ct).size
        val a = tokens(artist); val ca = tokens("${c.artist} ${c.title}")
        val artistScore = if (a.isEmpty()) 0.5 else a.count { it in ca }.toDouble() / a.size
        val durScore = when {
            durationMs <= 0 || c.durationMs <= 0 -> 0.5
            abs(durationMs - c.durationMs) <= DURATION_TOLERANCE_MS -> 1.0
            abs(durationMs - c.durationMs) <= 3 * DURATION_TOLERANCE_MS -> 0.3
            else -> 0.0
        }
        return titleScore * 0.5 + artistScore * 0.25 + durScore * 0.25
    }

    private fun tokens(s: String) = normalize(s).split(' ').filter { it.isNotEmpty() }.toSet()
}
