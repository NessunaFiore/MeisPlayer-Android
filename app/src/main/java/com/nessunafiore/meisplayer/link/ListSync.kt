package com.nessunafiore.meisplayer.link

import com.nessunafiore.meisplayer.data.db.ListState
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/**
 * Mantiene iguales las listas de este teléfono y las del PC vinculado. El PC compara y decide;
 * aquí se cuenta lo que hay y se aplica lo que pide. Nunca se toca un archivo de música.
 */
class ListSync(private val library: LibraryRepository, private val finder: LinkTrackFinder, private val videoOf: (String) -> String?) {
    private val dao get() = library.playlistDao

    /** Mientras dure la conexión. */
    suspend fun run(inbox: ReceiveChannel<Message>, send: suspend (Message) -> Unit) = coroutineScope {
        launch {
            var told: List<ListInfo>? = null
            library.version.collectLatest {
                // Varios cambios seguidos se cuentan juntos.
                if (told != null) delay(SETTLE_MS)
                val now = index()
                if (now != told) { quietly { send(Message.ListIndex(told == null, now)) }; told = now }
            }
        }
        val parts = HashMap<Long, List<LinkTrack>>()
        for (m in inbox) quietly {
            when (m) {
                is Message.ListWant -> m.ids.forEach { tell(it, send) }
                is Message.ListDrop -> if (m.id != 0L) withContext(Dispatchers.IO) { dao.delete(m.id); library.refreshLists() }
                is Message.ListPatch -> {
                    val add = parts.remove(m.token).orEmpty() + m.add
                    if (m.last) send(apply(m.copy(add = add))) else parts[m.token] = add
                }
                else -> Unit
            }
        }
    }

    private suspend fun index(): List<ListInfo> = withContext(Dispatchers.IO) {
        val ids = dao.trackIds()
        dao.lists().map { ListInfo(it.id, it.name, it.isFavorites, it.source, digest(it.name, ids[it.id].orEmpty())) }
    }

    private suspend fun tell(id: Long, send: suspend (Message) -> Unit) {
        val (name, tracks) = withContext(Dispatchers.IO) { dao.lists().firstOrNull { it.id == id }?.name to dao.tracks(id) }
        val digest = digest(name ?: return, tracks.map { it.id })
        val parts = tracks.chunked(PART).ifEmpty { listOf(emptyList()) }
        parts.forEachIndexed { i, part ->
            send(Message.ListTracks(id, digest, i == parts.lastIndex, withContext(Dispatchers.IO) { part.map(::travelling) }, part.map { it.id }))
        }
    }

    /** Un archivo bajado con la app sabe de qué canción en línea salió. */
    private fun travelling(track: Track): LinkTrack {
        val video = track.uri?.let(videoOf) ?: return LinkTrack.of(track)
        val song = LinkTrack.of(track.copy(videoId = video))
        return if (song.coverUrl == null && song.videoId != null) song.copy(coverUrl = "https://i.ytimg.com/vi/${song.videoId}/hqdefault.jpg") else song
    }

    private suspend fun apply(m: Message.ListPatch): Message {
        val none = Message.ListApplied(m.token, 0, "", "", emptyList())
        return try {
            val found = finder.resolveEach(m.add)
            val done = withContext(Dispatchers.IO) {
                dao.edit(m.id, m.name.ifBlank { "MeisPlayer" }, m.source) { arrange(it, m.drop, found.map { f -> f.getOrNull() }, m.order) }.also { library.refreshLists() }
            } ?: return none
            val (before, after) = done
            val keys = found.map { f -> f.fold({ it?.id }, { "" }) }
            Message.ListApplied(m.token, after.id, before?.let(::digest).orEmpty(), digest(after), keys)
        } catch (e: CancellationException) { throw e } catch (_: Exception) { none }
    }

    private suspend fun quietly(block: suspend () -> Unit) {
        // Un PC con una versión anterior rechaza estos mensajes; el resto del vínculo sigue.
        try { block() } catch (e: CancellationException) { throw e } catch (_: Exception) {}
    }

    companion object {
        /** Canciones por mensaje: el puente de internet no admite mensajes muy grandes. */
        private const val PART = 250
        private const val SETTLE_MS = 1_500L

        private fun digest(list: ListState) = digest(list.name, list.trackIds)

        fun digest(name: String, ids: List<String>): String =
            MessageDigest.getInstance("SHA-256").digest((listOf(name) + ids).joinToString("\n").toByteArray()).take(8).joinToString("") { "%02x".format(it) }

        /** Quita, añade y ordena. Lo que el PC no conoce se queda, al final. */
        fun arrange(now: List<Track>, drop: List<String>, added: List<Track?>, order: List<String>): List<Track> {
            val all = (now.filter { it.id !in drop } + added.filterNotNull()).distinctBy { it.id }
            val place = HashMap<String, Int>()
            order.forEachIndexed { i, key ->
                val id = if (key.startsWith("+")) key.drop(1).toIntOrNull()?.let(added::getOrNull)?.id else key
                if (id != null) place.putIfAbsent(id, i)
            }
            return all.sortedBy { place[it.id] ?: Int.MAX_VALUE }
        }
    }
}
