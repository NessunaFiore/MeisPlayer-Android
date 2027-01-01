package com.nessunafiore.meisplayer.link

import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Las canciones que en el PC son archivos llegan a las listas sin nada que reproducir aquí.
 * Se busca cada una y se completa, conservando su clave para que la lista siga igual en los dos.
 */
class LostTracks(private val library: LibraryRepository, private val find: suspend (List<LinkTrack>) -> List<Result<Track?>>) {
    /** Las que no existen no se vuelven a buscar hasta abrir otra vez la app; sin conexión, sí. */
    private val missing = HashSet<String>()

    private var job: Job? = null

    /** Al volver a la app se intenta de nuevo lo que falló sin internet. */
    fun watch(scope: CoroutineScope) {
        job?.cancel()
        job = scope.launch(Dispatchers.IO) { library.version.collectLatest { repair() } }
    }

    private suspend fun repair() {
        val lost = library.playlistDao.lost().filter { it.id !in missing }
        for (part in lost.chunked(PART)) {
            val done = part.zip(find(part.map(LinkTrack::of))).count { (track, answer) ->
                val found = answer.getOrNull()
                if (found != null) library.playlistDao.update(complete(track, found)) else if (answer.isSuccess) missing += track.id
                found != null
            }
            if (done > 0) library.refreshLists()
        }
    }

    companion object {
        private const val PART = 8

        fun complete(track: Track, found: Track) =
            track.copy(uri = found.uri, videoId = found.videoId, coverUrl = track.coverUrl ?: found.coverUrl, durationMs = track.durationMs.takeIf { it > 0 } ?: found.durationMs)
    }
}
