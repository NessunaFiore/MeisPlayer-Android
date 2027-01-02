package com.nessunafiore.meisplayer.feature.library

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
    suspend fun tracksOf(id: Long): List<Track> = library.tracksOf(id)
    fun renameList(id: Long, name: String) = library.renameList(id, name)
    fun deleteList(id: Long) = library.deleteList(id)
}

@Composable
fun libraryViewModel() = graphViewModel { LibraryViewModel(library, artistPhotos, settings) }
