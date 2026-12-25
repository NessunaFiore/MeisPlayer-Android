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
class SpotifyImporter(private val api: SpotifyApi, private val yt: YtMusic, private val library: LibraryRepository) {

    data class Progress(val name: String, val done: Int, val total: Int)

    private val _progress = MutableStateFlow<Progress?>(null)
    /** Copia en curso, o null. Vive aquí para que la pantalla pueda cerrarse mientras tanto. */
    val progress: StateFlow<Progress?> = _progress.asStateFlow()

    suspend fun import(list: SpotifyPlaylist): ImportResult {
        _progress.value = Progress(list.name, 0, list.total)
        try { return copy(list) } finally { _progress.value = null }
    }

    private suspend fun copy(list: SpotifyPlaylist): ImportResult {
        val source = api.tracks(list.id)
        val gate = Semaphore(4)
        var done = 0
        val matched = coroutineScope {
            source.map { s ->
                async {
                    val m = gate.withPermit {
                        runCatching { Matcher.best(s.title, s.artist, s.durationMs, yt.searchSongs("${s.title} ${s.artist}")) }.getOrNull()
                    }
                    synchronized(this@SpotifyImporter) { done++; _progress.value = Progress(list.name, done, source.size) }
                    m
                }
            }.awaitAll()
        }
        val tracks: List<Track> = matched.filterNotNull().distinctBy { it.id }
        val id = library.importList(list.name, tracks)
        return ImportResult(id, tracks.size, source.size)
    }
}
