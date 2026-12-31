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
import java.util.concurrent.atomic.AtomicBoolean

/** [cut]: la lista llegó al límite de la página pública y puede tener más canciones. */
data class ImportResult(val listId: Long, val found: Int, val total: Int, val cut: Boolean = false)

/** Canciones de un enlace; [listId] solo si es de una lista. */
data class FoundList(val name: String, val listId: String?, val tracks: List<Track>)

/** Trae una lista de Spotify: cada canción se busca en YouTube Music y se guarda como lista propia. */
class SpotifyImporter(
    private val api: SpotifyApi,
    private val open: SpotifyPublic,
    private val yt: YtMusic,
    private val library: LibraryRepository,
    private val onMissing: (SpotifyTrack) -> Unit = {},
) {

    data class Progress(val name: String, val done: Int, val total: Int)

    private val _progress = MutableStateFlow<Progress?>(null)
    /** Copia en curso, o null. Vive aquí para que la pantalla pueda cerrarse mientras tanto. */
    val progress: StateFlow<Progress?> = _progress.asStateFlow()
    private val busy = AtomicBoolean(false)

    suspend fun import(list: SpotifyPlaylist): ImportResult = track(list.name, list.total) { save(list.name, SpotifyPublic.listId(list.id), api.tracks(list.id)) }

    /** Copia una lista pública por su enlace, sin claves. */
    suspend fun import(link: String): ImportResult = track("Spotify", 0) { 
        val source = open.read(link)
        save(source.name, SpotifyPublic.listOf(link), source.tracks).copy(cut = source.tracks.size >= SpotifyPublic.LIMIT)
    }

    /** Las canciones de un enlace público, tal como suenan en YouTube Music. */
    suspend fun find(link: String): FoundList = track("Spotify", 0) { open.read(link).let { FoundList(it.name, SpotifyPublic.listOf(link), match(it.name, it.tracks)) } }

    private suspend fun <T> track(name: String, total: Int, block: suspend () -> T): T {
        if (!busy.compareAndSet(false, true)) throw IllegalStateException("import_in_progress")
        _progress.value = Progress(name, 0, total)
        try { return block() } finally { _progress.value = null; busy.set(false) }
    }

    private suspend fun save(name: String, remoteId: String?, source: List<SpotifyTrack>): ImportResult {
        val tracks = match(name, source)
        return ImportResult(library.importList(name, tracks, remoteId), tracks.size, source.size)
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
                    if (m == null) onMissing(s)
                    synchronized(this@SpotifyImporter) { done++; _progress.value = Progress(name, done, source.size) }
                    m
                }
            }.awaitAll()
        }.filterNotNull().distinctBy { it.id }
    }
}
