package com.nessunafiore.meisplayer.streaming

import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.source.MusicCatalog
import kotlinx.coroutines.CancellationException

/** Canciones parecidas a una dada, sin incluirla. La usa "Iniciar radio". */
class Radio(private val catalog: MusicCatalog, private val library: LibraryRepository) {
    suspend fun similarTo(track: Track): List<Track> {
        val online = try { catalog.similarTo(track) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
        return online.ifEmpty { offline(track, library.songs.value) }
    }

    companion object {
        private const val OFFLINE_SIZE = 40

        /** Sin conexión o sin coincidencias: lo del mismo artista y luego el resto de la biblioteca, al azar. */
        fun offline(track: Track, songs: List<Track>): List<Track> {
            val (same, rest) = songs.filter { it.id != track.id }.partition { it.artist.equals(track.artist, ignoreCase = true) }
            return (same.shuffled() + rest.shuffled()).take(OFFLINE_SIZE)
        }
    }
}
