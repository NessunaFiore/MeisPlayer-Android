package com.nessunafiore.meisplayer.data.library

import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.model.Track

/** Lo que muestra la biblioteca, ya agrupado: lo del teléfono y lo guardado en línea. */
data class LibraryContent(
    /** Canciones del teléfono, sin las carpetas excluidas. */
    val local: List<Track> = emptyList(),
    /** Canciones en línea guardadas en cualquier lista. */
    val online: List<Track> = emptyList(),
    /** Las dos juntas, sin repetir. */
    val all: List<Track> = emptyList(),
    val albums: List<Group> = emptyList(),
    val artists: List<Group> = emptyList(),
    val folders: List<Group> = emptyList(),
    /** Falso hasta la primera lectura: aún no se sabe si está vacía. */
    val ready: Boolean = false,
) {
    fun search(query: String, lists: List<Playlist>): LibraryHits {
        if (query.isBlank()) return LibraryHits()
        val fits = matcher(query)
        val (albumLists, playlists) = lists.filter { !it.isFavorites && fits("${it.name} ${if (it.isAlbum) it.artist else ""}") }.partition { it.isAlbum }
        return LibraryHits(
            all.filterQuery(query), albumLists, albums.filter { fits("${it.title} ${it.subtitle}") }, artists.filter { fits(it.title) }, playlists,
        )
    }

    companion object {
        fun of(songs: List<Track>, online: List<Track>, excluded: Set<String>): LibraryContent {
            val local = songs.filter { it.folder !in excluded }
            val all = mergeTracks(local, online)
            // Una canción suelta en línea no es un álbum: los de YouTube se guardan enteros, como lista.
            return LibraryContent(local, online, all, local.groupByAlbum(), all.groupByArtist(), local.groupByFolder(), ready = true)
        }
    }
}

/** Lo que coincide con una búsqueda dentro de la biblioteca. */
data class LibraryHits(
    val songs: List<Track> = emptyList(),
    /** Álbumes de YouTube guardados. */
    val savedAlbums: List<Playlist> = emptyList(),
    val albums: List<Group> = emptyList(),
    val artists: List<Group> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
)
