package com.nessunafiore.meisplayer.streaming.source

import com.nessunafiore.meisplayer.model.Track

enum class SourceId { AUDIUS, YOUTUBE }

/** Lista, álbum o género abierto desde Explorar. */
data class MusicCollection(val title: String, val subtitle: String, val cover: String?, val tracks: List<Track>)

/** Catálogo de música en línea. Para añadir otro servicio basta con implementarla y registrarla en [MusicCatalog]. */
interface MusicSource {
    val id: SourceId
    /** El usuario puede apagar una fuente en Ajustes. */
    val enabled: Boolean get() = true

    suspend fun search(query: String): List<Track>

    /** Indica si esta fuente sabe buscar canciones parecidas a [track]. */
    fun handles(track: Track): Boolean
    suspend fun similarTo(track: Track): List<Track>

    fun opens(collectionId: String): Boolean
    suspend fun collection(collectionId: String, title: String): MusicCollection
}
