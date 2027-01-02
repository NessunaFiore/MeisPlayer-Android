package com.nessunafiore.meisplayer.feature.library

import android.util.LruCache
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onEach
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.artists.ArtistPhotos
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.library.LibraryContent
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

/** Las canciones y listas guardadas en el teléfono, con las fotos de sus artistas. */
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(private val library: LibraryRepository, private val artists: ArtistPhotos, settings: SettingsStore) : ViewModel() {
    val songs = library.songs
    val scanning = library.scanning
    val playlists = library.playlists
    val photos = artists.photos
    /** Solo se calcula mientras alguna pantalla lo muestra, y cambia solo con las canciones y las listas. */
    val content: StateFlow<LibraryContent> = combine(
        library.songs,
        library.version.mapLatest { library.onlineTracks() }.distinctUntilChanged(),
        settings.state.map { it.excludedFolders }.distinctUntilChanged(),
        LibraryContent::of,
    ).flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryContent())

    fun rescan() = library.rescan()
    fun loadPhotos(names: List<String>) { if (names.isNotEmpty()) artists.ensure(names) }
    private val opened = LruCache<Long, List<Track>>(OPENED)
    /** Lo último que se leyó de una lista: al volver a ella se ve al instante, en el mismo sitio. */
    fun lastTracks(id: Long): List<Track>? = opened[id]
    /** Las canciones de una lista, al día con cualquier cambio. */
    fun tracksOf(id: Long): Flow<List<Track>> = library.version.filter { it > 0 }.mapLatest { library.tracksOf(id) }.distinctUntilChanged().onEach { opened.put(id, it) }
    fun renameList(id: Long, name: String) = library.renameList(id, name)

    private companion object { const val OPENED = 20 }
}

@Composable
fun libraryViewModel() = graphViewModel { LibraryViewModel(library, artistPhotos, settings) }
