package com.nessunafiore.meisplayer.taste

import com.nessunafiore.meisplayer.model.Track

/** «Tus artistas»: primero los más escuchados; después, los que tienen más canciones en la biblioteca. */
object TopArtists {
    private const val EACH = 15
    private fun key(t: Track) = t.artist.trim().lowercase()

    /** [heard]: una canción por artista, del más al menos escuchado. */
    fun of(heard: List<Track>, library: List<Track>): List<Track> {
        val first = heard.filter { it.artist.isNotBlank() }.distinctBy(::key).take(EACH)
        val known = first.mapTo(HashSet(), ::key)
        val owned = library.filter { it.artist.isNotBlank() && key(it) !in known }.groupBy(::key).values
            .sortedWith(compareByDescending<List<Track>> { it.size }.thenBy { key(it.first()) })
            .take(EACH).map { songs -> songs.firstOrNull { it.coverUrl != null } ?: songs.first() }
        return first + owned
    }
}
