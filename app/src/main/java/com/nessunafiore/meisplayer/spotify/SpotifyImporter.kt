package com.nessunafiore.meisplayer.spotify

import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.Matcher
import com.nessunafiore.meisplayer.streaming.YtMusic
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class ImportResult(val listId: Long, val found: Int, val total: Int)

/** Trae una lista de Spotify: cada canción se busca en YouTube Music y se guarda como lista propia. */
class SpotifyImporter(private val api: SpotifyApi, private val open: SpotifyPublic, private val yt: YtMusic, private val library: LibraryRepository) {

    data class Progress(val name: String, val done: Int, val total: Int)

    private val _progress = MutableStateFlow<Progress?>(null)
    /** Copia en curso, o null. Vive aquí para que la pantalla pueda cerrarse mientras tanto. */
    val progress: StateFlow<Progress?> = _progress.asStateFlow()

    suspend fun import(list: SpotifyPlaylist): ImportResult = track(list.name, list.total) { save(list.name, api.tracks(list.id)) }

    /** Copia una lista pública por su enlace, sin claves. */
    suspend fun import(link: String): ImportResult = track("Spotify", 0) { open.read(link).let { save(it.name, it.tracks) } }

    /** Las canciones de un enlace público, tal como suenan en YouTube Music. */
    suspend fun find(link: String): List<Track> = track("Spotify", 0) { open.read(link).let { match(it.name, it.tracks) } }

    private suspend fun <T> track(name: String, total: Int, block: suspend () -> T): T {
        _progress.value = Progress(name, 0, total)
        try { return block() } finally { _progress.value = null }
    }

    private suspend fun save(name: String, source: List<SpotifyTrack>): ImportResult {
        val tracks = match(name, source)
        return ImportResult(library.importList(name, tracks), tracks.size, source.size)
    }

    private suspend fun match(name: String, source: List<SpotifyTrack>): List<Track> {
        val gate = Semaphore(4)
        var done = 0
        return coroutineScope {
            source.map { s ->
                async {
                    val m = gate.withPermit {
                        runCatching { Matcher.best(s.title, s.artist, s.durationMs, yt.searchSongs("${s.title} ${s.artist}")) }.getOrNull()
                    }
                    synchronized(this@SpotifyImporter) { done++; _progress.value = Progress(name, done, source.size) }
                    m
                }
            }.awaitAll()
        }.filterNotNull().distinctBy { it.id }
    }
}
