package com.nessunafiore.meisplayer.link

import com.nessunafiore.meisplayer.core.util.normalize
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.Matcher
import com.nessunafiore.meisplayer.streaming.YtMusic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Encuentra en este teléfono las canciones que manda el PC. Las que no aparecen se omiten. */
class LinkTrackFinder(private val library: LibraryRepository, private val yt: YtMusic) {
    suspend fun resolve(tracks: List<LinkTrack>): List<Track> = resolveEach(tracks).mapNotNull { it.getOrNull() }

    /** Una respuesta por canción. Nula: no existe; un fallo: no se pudo buscar. */
    suspend fun resolveEach(tracks: List<LinkTrack>): List<Result<Track?>> = coroutineScope {
        val local = library.songs.value.associateBy { key(it.title, it.artist) }
        val turns = Semaphore(4)
        tracks.map { t ->
            async {
                t.videoId?.let { return@async Result.success(Track.stream(it, t.title, t.artist, t.album.orEmpty(), t.durationMs, t.coverUrl)) }
                t.audiusId?.let { return@async Result.success(Track("audius:$it", t.title, t.artist, t.album.orEmpty(), t.durationMs, videoId = Track.AUDIUS_PREFIX + it, coverUrl = t.coverUrl)) }
                local[key(t.title, t.artist)]?.let { Result.success(it) } ?: turns.withPermit {
                    runCatching { Matcher.best(t.title, t.artist, t.durationMs, yt.searchSongs("${t.artist} ${t.title}".trim())) }.onFailure { if (it is CancellationException) throw it }
                }
            }
        }.awaitAll()
    }

    private fun key(title: String, artist: String) = normalize(title) to normalize(artist)
}
