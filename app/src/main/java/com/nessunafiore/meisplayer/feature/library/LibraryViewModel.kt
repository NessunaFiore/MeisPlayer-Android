package com.nessunafiore.meisplayer.feature.library

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.artists.ArtistPhotos
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.model.Track

/** Las canciones y listas guardadas en el teléfono, con las fotos de sus artistas. */
class LibraryViewModel(private val library: LibraryRepository, private val artists: ArtistPhotos) : ViewModel() {
    val songs = library.songs
    val scanning = library.scanning
    val playlists = library.playlists
    val photos = artists.photos

    fun rescan() = library.rescan()
    fun loadPhotos(names: List<String>) = artists.ensure(names)
    suspend fun tracksOf(id: Long): List<Track> = library.tracksOf(id)
    fun renameList(id: Long, name: String) = library.renameList(id, name)
    fun deleteList(id: Long) = library.deleteList(id)
}

@Composable
fun libraryViewModel() = graphViewModel { LibraryViewModel(library, artistPhotos) }
