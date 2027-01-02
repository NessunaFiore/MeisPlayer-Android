package com.nessunafiore.meisplayer.feature.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.data.library.groupByAlbum
import com.nessunafiore.meisplayer.data.pins.Pin
import com.nessunafiore.meisplayer.data.pins.PinKind
import com.nessunafiore.meisplayer.data.pins.PinStore
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.taste.AlbumPick
import com.nessunafiore.meisplayer.taste.ExploreRepository
import com.nessunafiore.meisplayer.taste.HomePicks
import com.nessunafiore.meisplayer.taste.RecommendationRepository
import com.nessunafiore.meisplayer.taste.TasteRepository
import com.nessunafiore.meisplayer.taste.TopArtists
import com.nessunafiore.meisplayer.wrapped.WrappedPeriod
import com.nessunafiore.meisplayer.wrapped.WrappedRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Lo que se ve al abrir la app. */
data class Home(
    val quick: List<Track> = emptyList(),
    /** Lo fijado que aún se puede abrir, por clase. */
    val pins: Map<PinKind, List<Pin>> = emptyMap(),
    val albums: List<AlbumPick> = emptyList(),
    /** Una canción por artista, para usar su portada si aún no hay foto. */
    val artists: List<Track> = emptyList(),
    val recent: List<Track> = emptyList(),
    /** Falso hasta tener la primera respuesta. */
    val ready: Boolean = false,
)

/** Arma el inicio con el historial, lo fijado, la biblioteca y las recomendaciones. */
class ExploreViewModel(
    library: LibraryRepository,
    taste: TasteRepository,
    private val explore: ExploreRepository,
    private val recommended: RecommendationRepository,
    pins: PinStore,
    store: SettingsStore,
    private val wrappedRepo: WrappedRepository,
    private val loadOffline: () -> List<Track>,
) : ViewModel() {
    val settings = store.state
    val wrapped = wrappedRepo.state
    /** Las filas de YouTube Music: mezclas, novedades, playlists… */
    val feed = explore.feed
    private val _offline = MutableStateFlow<List<Track>>(emptyList())
    val offline: StateFlow<List<Track>> = _offline.asStateFlow()

    /** Falta algo por llegar de internet. */
    val loading: StateFlow<Boolean> = combine(explore.feed, recommended.state) { feed, more -> feed.loading || more.loading }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)
    /** No se pudo leer nada de YouTube Music. */
    val failed: StateFlow<Boolean> = explore.feed.map { it.empty && !it.loading }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val local = combine(library.songs, store.state.map { it.excludedFolders }.distinctUntilChanged()) { songs, excluded -> songs.filter { it.folder !in excluded } }
    private val owned = combine(local, library.playlists, library.version) { songs, lists, version -> Owned(songs, lists, version > 0) }
    private class Owned(val songs: List<Track>, val lists: List<com.nessunafiore.meisplayer.model.Playlist>, val read: Boolean) {
        val files = songs.mapTo(HashSet()) { it.id }
        val albums = songs.groupByAlbum()
        /** Un archivo borrado, o de una carpeta excluida, ya no se ofrece. */
        fun has(track: Track) = !track.id.startsWith("local:") || track.id in files
        fun has(pin: Pin) = when {
            pin.track != null -> has(pin.track)
            pin.ref.startsWith(Pin.LIST) -> lists.any { Pin.LIST + it.id == pin.ref }
            pin.ref.startsWith(Pin.GROUP + "album:") -> albums.any { Pin.GROUP + it.key == pin.ref }
            else -> true
        }
    }

    val home: StateFlow<Home> = combine(taste.taste, pins.items, owned, explore.feed, recommended.state) { heard, pinned, owned, feed, more ->
        if (!owned.read) return@combine Home()
        val valid = pinned.filter(owned::has)
        val songs = HomePicks.alternate(more.songs, HomePicks.songsOf(feed.youtube)).filter(owned::has)
        val recent = heard.recent.filter(owned::has)
        val ids = recent.mapTo(HashSet()) { it.id }
        val pins = valid.groupBy { it.kind }
        val artists = TopArtists.of(heard.artists, owned.songs)
        val known = pins[PinKind.ALBUM].orEmpty().mapTo(HashSet()) { it.ref }
        val albums = HomePicks.albums(
            artists.map { it.artist }, owned.lists.filter { it.isAlbum && Pin.YOUTUBE + it.source !in known }, owned.albums.filter { Pin.GROUP + it.key !in known },
            more.albums.filter { Pin.YOUTUBE + it.browseId !in known }, HomePicks.albumsOf(feed.youtube).filter { Pin.YOUTUBE + it.browseId !in known },
        )
        Home(HomePicks.quick(recent, pins[PinKind.SONG].orEmpty().mapNotNull { it.track }, songs.filter { it.id !in ids }), pins, albums, artists, recent, ready = true)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Home())

    fun load() { explore.refresh(); recommended.refresh() }

    fun retry() { explore.refresh(force = true); recommended.refresh(force = true) }
    suspend fun reload() {
        val more = recommended.refresh(force = true)
        explore.refresh(force = true)?.join()
        more?.join()
    }

    fun refreshOffline() {
        viewModelScope.launch(Dispatchers.IO) { _offline.value = loadOffline() }
    }

    fun dismissWrappedBanner(period: WrappedPeriod) { wrappedRepo.dismissBanner(period) }
}
