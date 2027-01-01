package com.nessunafiore.meisplayer.skin

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.PlayerConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Lo que se puede oír sin internet: los archivos del teléfono y las canciones en línea ya descargadas. */
class LocalMusic(private val songs: () -> List<Track>, private val fileOf: (String) -> String?, private val exists: (String) -> Boolean) {
    /** Una canción descargada usa la portada del teléfono y, si Android aún no la tiene, conserva la suya. */
    suspend fun of(tracks: List<Track>): List<Track> = withContext(Dispatchers.IO) {
        val covers by lazy { songs().associate { it.uri to it.coverUrl } }
        tracks.mapNotNull { track -> if (track.isLocal) track else track.videoId?.let(fileOf)?.let { track.copy(uri = it, coverUrl = covers[it]?.takeIf(exists) ?: track.coverUrl) } }
    }

    /** Mantiene la cola solo con canciones del teléfono; la que suena sigue por donde iba. */
    suspend fun guard(player: PlayerConnection) {
        player.ui.map { it.queue }.distinctUntilChanged().collectLatest { queue ->
            if (queue.all { it.isLocal }) return@collectLatest
            player.keepOnly(of(queue).associateBy { it.id })
        }
    }

    companion object {
        /** Dónde queda la canción actual al quitar las que no están; falso si es una de ellas. */
        fun place(ids: List<String>, index: Int, kept: Set<String>): Pair<Int, Boolean> {
            val before = ids.take(index.coerceAtLeast(0)).count { it in kept }
            return before to (ids.getOrNull(index) in kept)
        }
    }
}
