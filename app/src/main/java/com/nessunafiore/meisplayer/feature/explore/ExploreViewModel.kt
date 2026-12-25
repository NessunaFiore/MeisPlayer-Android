package com.nessunafiore.meisplayer.feature.explore

import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.artists.ArtistPhotos
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.taste.ExploreRepository
import com.nessunafiore.meisplayer.taste.TasteRepository
import kotlinx.coroutines.delay

/** Une lo que muestra Explorar: biblioteca, gustos, fotos y recomendaciones. */
class ExploreViewModel(
    library: LibraryRepository, taste: TasteRepository,
    private val explore: ExploreRepository, private val photosOf: ArtistPhotos, private val store: SettingsStore,
) : ViewModel() {
    val songs = library.songs
    val taste = taste.taste
    val feed = explore.feed
    val photos = photosOf.photos
    val settings = store.state

    /** Deja marcar varios géneros seguidos sin una recarga por toque. */
    suspend fun onTasteChanged() {
        if (!feed.value.empty) delay(700)
        explore.refresh()
    }

    fun retry() { explore.refresh(force = true) }
    suspend fun reload() { explore.refresh(force = true)?.join() }

    fun loadPhotos(artists: List<String>) { if (artists.isNotEmpty()) photosOf.ensure(artists) }

    fun toggleGenre(genre: String) =
        store.update { it.copy(genres = if (genre in it.genres) it.genres - genre else it.genres + genre) }
}
