package com.nessunafiore.meisplayer.feature.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.artists.ArtistPhotos
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.taste.ExploreRepository
import com.nessunafiore.meisplayer.taste.TasteRepository
import com.nessunafiore.meisplayer.taste.TopArtists
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** Une lo que muestra Explorar: biblioteca, gustos, fotos y recomendaciones. */
class ExploreViewModel(
    library: LibraryRepository, taste: TasteRepository,
    private val explore: ExploreRepository, private val photosOf: ArtistPhotos, store: SettingsStore,
) : ViewModel() {
    val songs = library.songs
    val taste = taste.taste
    val feed = explore.feed
    val photos = photosOf.photos
    val settings = store.state
    /** Una canción por artista, para usar su portada si aún no hay foto. */
    val artists = combine(taste.taste, library.songs) { t, songs -> TopArtists.of(t.artists, songs) }
        .flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun load() { explore.refresh() }

    fun retry() { explore.refresh(force = true) }
    suspend fun reload() { explore.refresh(force = true)?.join() }

    fun loadPhotos(artists: List<String>) { if (artists.isNotEmpty()) photosOf.ensure(artists) }
}
