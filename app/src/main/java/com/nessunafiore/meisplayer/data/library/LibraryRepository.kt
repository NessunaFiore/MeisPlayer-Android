package com.nessunafiore.meisplayer.data.library

import android.content.Context
import android.util.Log
import com.nessunafiore.meisplayer.core.util.Rerun
import com.nessunafiore.meisplayer.data.db.LibraryDao
import com.nessunafiore.meisplayer.data.db.MeisDb
import com.nessunafiore.meisplayer.data.db.PlaylistDao
import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Biblioteca local, listas y favoritas. Todo el trabajo de disco corre en Dispatchers.IO. */
class LibraryRepository(
    private val context: Context,
    private val scope: CoroutineScope,
    val library: LibraryDao,
    val playlistDao: PlaylistDao,
) {
    private val scanner = MediaStoreScanner(context)

    private val _songs = MutableStateFlow<List<Track>>(emptyList())
    val songs: StateFlow<List<Track>> = _songs.asStateFlow()
    private val reading = Rerun(scope, ::read)
    val scanning: StateFlow<Boolean> = reading.running
    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()
    private val _favorites = MutableStateFlow<Set<String>>(emptySet())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()
    private val _version = MutableStateFlow(0)
    /** Cambia con cualquier cambio en las listas. */
    val version: StateFlow<Int> = _version.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            _songs.value = library.all()
            refreshLists()
        }
    }

    /** Vuelve a leer MediaStore (con permiso ya concedido). */
    fun rescan() = reading.ask()

    private fun read() {
        try {
            // Si el sistema no responde no se sabe qué hay: se queda lo que ya estaba.
            val found = scanner.scan() ?: return
            library.replaceAll(found)
            _songs.value = found
        } catch (e: RuntimeException) {
            Log.w("MeisLibrary", "no se pudo leer la biblioteca", e)
        }
    }

    fun refreshLists() {
        _playlists.value = playlistDao.lists()
        _favorites.value = playlistDao.favoriteIds()
        _version.update { it + 1 }
    }

    suspend fun tracksOf(id: Long): List<Track> = withContext(Dispatchers.IO) { playlistDao.tracks(id) }

    suspend fun onlineTracks(): List<Track> = withContext(Dispatchers.IO) { playlistDao.onlineTracks() }

    fun io(block: () -> Unit) { scope.launch(Dispatchers.IO) { block(); refreshLists() } }

    fun createList(name: String) = io { playlistDao.create(name.trim()) }
    fun renameList(id: Long, name: String) = io { playlistDao.rename(id, name.trim()) }
    fun deleteList(id: Long) = io { playlistDao.delete(id) }
    fun addToList(id: Long, tracks: List<Track>) = io { playlistDao.add(id, tracks) }
    fun removeFromList(id: Long, trackId: String) = io { playlistDao.remove(id, trackId) }
    fun toggleFavorite(track: Track) = io { playlistDao.toggleFavorite(track) }

    suspend fun listsWith(trackId: String): Set<Long> = withContext(Dispatchers.IO) { playlistDao.listsWith(trackId) }

    /** Añade una canción, una sola vez, y comprueba que quedó guardada; falla si no. */
    suspend fun put(id: Long, track: Track) = withContext(Dispatchers.IO) {
        check(playlistDao.lists().any { it.id == id }) { "la lista $id ya no existe" }
        playlistDao.add(id, listOf(track))
        refreshLists()
        check(playlistDao.contains(id, track.id)) { "no se guardó en la lista $id" }
    }

    /** Guarda una lista y devuelve su id. Con [source], si ya se había traído solo añade lo que falte. */
    suspend fun importList(name: String, tracks: List<Track>, source: String? = null): Long = withContext(Dispatchers.IO) {
        val id = source?.let(playlistDao::findBySource) ?: playlistDao.create(name, source)
        playlistDao.add(id, tracks)
        refreshLists()
        id
    }
}
