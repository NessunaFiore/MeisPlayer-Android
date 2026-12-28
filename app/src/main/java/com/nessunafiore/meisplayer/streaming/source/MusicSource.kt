package com.nessunafiore.meisplayer.streaming.source

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.Card
import com.nessunafiore.meisplayer.streaming.Shelf

enum class SourceId { AUDIUS, YOUTUBE }

/** Lista, álbum, género o artista abierto. Solo un artista trae [shelves] (sus discos) y [about]. */
data class MusicCollection(
    val title: String, val subtitle: String, val cover: String?, val tracks: List<Track>,
    val shelves: List<Shelf> = emptyList(), val about: ArtistAbout = ArtistAbout(),
)

/** Portada ancha y biografía de un artista; null lo que YouTube Music no da. */
data class ArtistAbout(val banner: String? = null, val biography: String? = null)

/** Lo que se puede abrir de una búsqueda: artistas y, aparte, playlists y álbumes. */
data class FoundLists(val artists: List<Card> = emptyList(), val lists: List<Card> = emptyList())

/** Catálogo de música en línea. Para añadir otro servicio basta con implementarla y registrarla en [MusicCatalog]. */
interface MusicSource {
    val id: SourceId
    /** Una fuente apagada no se usa. */
    val enabled: Boolean get() = true

    suspend fun search(query: String): List<Track>

    /** Vacío en las fuentes que solo buscan canciones. */
    suspend fun searchLists(query: String): FoundLists = FoundLists()

    /** Indica si esta fuente sabe buscar canciones parecidas a [track]. */
    fun handles(track: Track): Boolean
    suspend fun similarTo(track: Track): List<Track>

    fun opens(collectionId: String): Boolean
    suspend fun collection(collectionId: String, title: String): MusicCollection
}
