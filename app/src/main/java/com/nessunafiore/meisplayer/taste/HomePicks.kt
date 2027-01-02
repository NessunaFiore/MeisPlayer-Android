package com.nessunafiore.meisplayer.taste

import com.nessunafiore.meisplayer.data.library.Group
import com.nessunafiore.meisplayer.data.library.primaryArtist
import com.nessunafiore.meisplayer.data.library.songKey
import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.Card
import com.nessunafiore.meisplayer.streaming.InnerTubeParser
import com.nessunafiore.meisplayer.streaming.Shelf

/** Un álbum para recomendar: de YouTube Music, guardado en la biblioteca o formado con archivos del teléfono. */
sealed interface AlbumPick {
    val title: String
    val artist: String
    val cover: String?

    data class Online(val browseId: String, override val title: String, override val artist: String, override val cover: String?) : AlbumPick
    data class Saved(val list: Playlist) : AlbumPick {
        override val title get() = list.name
        override val artist get() = list.artist
        override val cover get() = list.cover
    }
    data class Local(val group: Group) : AlbumPick {
        override val title get() = group.title
        override val artist get() = group.subtitle
        override val cover get() = group.cover
    }
}

/** Decide qué se ve en el inicio a partir de lo que se oyó, lo fijado y lo que proponen los servicios. */
object HomePicks {
    const val QUICK = 10
    private const val ALBUMS = 16

    /**
     * Selección rápida: un poco de cada clase, intercaladas y sin repetir. Si una se queda corta, las demás ocupan su sitio.
     */
    fun quick(recent: List<Track>, pinned: List<Track>, recommended: List<Track>): List<Track> =
        alternate(recent, pinned, recommended).distinctBy(::songKey).distinctBy { it.id }.take(QUICK)

    /** Las canciones de las filas de YouTube Music. */
    fun songsOf(shelves: List<Shelf>): List<Track> = shelves.flatMap { it.cards }.mapNotNull { it.track }

    fun albumsOf(shelves: List<Shelf>): List<AlbumPick.Online> = shelves.flatMap { it.cards }.mapNotNull { online(it) }

    /** [artist]: cuando la página es la de un artista, su tarjeta solo dice el año. */
    fun online(card: Card, artist: String? = null): AlbumPick.Online? {
        val id = card.browseId?.takeIf { it.startsWith("MPRE") } ?: return null
        return AlbumPick.Online(id, card.title, artist ?: InnerTubeParser.withoutKind(card.subtitle).substringBefore(" • "), card.cover)
    }

    /**
     * Álbumes de los artistas que más se escuchan, los de la biblioteca primero en cada vuelta; después, lo que propone
     * YouTube Music. [artists]: nombres, del más al menos escuchado.
     */
    fun albums(artists: List<String>, saved: List<Playlist>, local: List<Group>, discs: List<AlbumPick.Online>, feed: List<AlbumPick.Online>): List<AlbumPick> {
        val rank = artists.map(::artistKey).withIndex().reversed().associate { it.value to it.index }
        val owned = saved.map(AlbumPick::Saved) + local.map(AlbumPick::Local)
        val known = owned.filter { artistKey(it.artist) in rank }.sortedBy { rank.getValue(artistKey(it.artist)) }
        return alternate(known, discs, feed).distinctBy { "${it.title.trim().lowercase()}|${artistKey(it.artist)}" }.take(ALBUMS)
    }

    private fun artistKey(name: String) = primaryArtist(name).lowercase()

    /** Uno de cada lista por vuelta, hasta agotarlas. */
    fun <T> alternate(vararg lists: List<T>): List<T> =
        (0 until (lists.maxOfOrNull { it.size } ?: 0)).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }
}
