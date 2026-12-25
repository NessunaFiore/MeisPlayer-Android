package com.nessunafiore.meisplayer.taste

import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.Shelf
import com.nessunafiore.meisplayer.streaming.YtMusic
import com.nessunafiore.meisplayer.streaming.audius.AudiusClient
import com.nessunafiore.meisplayer.streaming.audius.AudiusPlaylist
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ExploreFeed(
    val loading: Boolean = true,
    val forYou: List<Track> = emptyList(),
    val genres: List<Pair<String, List<Track>>> = emptyList(),
    val playlists: List<AudiusPlaylist> = emptyList(),
    val youtube: List<Shelf> = emptyList(),
) {
    val empty get() = forYou.isEmpty() && genres.isEmpty() && playlists.isEmpty() && youtube.isEmpty()
}

/** Contenido remoto de Explorar. Vive fuera de la pantalla para no recargar al cambiar de pestaña. */
class ExploreRepository(
    private val scope: CoroutineScope, private val audius: AudiusClient, private val yt: YtMusic,
    private val taste: TasteRepository, private val settings: SettingsStore,
) {
    private val _feed = MutableStateFlow(ExploreFeed())
    val feed: StateFlow<ExploreFeed> = _feed.asStateFlow()
    private var loadedAt = 0L
    private var loadedFor: Any? = null
    private var job: Job? = null

    /** Carga si no hay nada, si pasó un rato o si cambiaron los gustos elegidos. */
    @Synchronized
    fun refresh(force: Boolean = false): Job? {
        val key = settings.value.genres to settings.value.youtube
        val fresh = System.currentTimeMillis() - loadedAt < FRESH_MS && loadedFor == key
        if (fresh && !force && (job?.isActive == true || !_feed.value.empty)) return job
        loadedAt = System.currentTimeMillis(); loadedFor = key
        job?.cancel()
        _feed.value = _feed.value.copy(loading = true)
        // Si no llegó nada (sin conexión) se conserva lo que ya se veía.
        job = scope.launch { val loaded = load(); _feed.value = if (loaded.empty) _feed.value.copy(loading = false) else loaded }
        return job
    }

    private suspend fun load(): ExploreFeed = coroutineScope {
        val known = taste.load()
        val top = TasteEngine.topGenres(settings.value.genres, known.genres)
        val lists = async { runCatching { audius.playlists() }.getOrDefault(emptyList()) }
        val home = async { if (settings.value.youtube) runCatching { yt.home() }.getOrDefault(emptyList()) else emptyList() }
        // Un artista que se escucha a menudo aporta sus otras canciones.
        val artists = known.frequent.mapNotNull { it.artistId }.distinct().take(2)
            .map { id -> async { runCatching { audius.artistTracks(id) }.getOrDefault(emptyList()) } }
        val genres = top.map { g -> async { g to runCatching { audius.trending(g) }.getOrDefault(emptyList()) } }
            .awaitAll().filter { it.second.isNotEmpty() }
        val heard = (known.recent + known.frequent).mapTo(HashSet()) { it.id }
        val forYou = TasteEngine.mix(artists.awaitAll() + genres.map { it.second }, heard, FOR_YOU)
        val shown = forYou.mapTo(HashSet()) { it.id }
        ExploreFeed(
            false, forYou, genres.map { (g, l) -> g to l.filter { it.id !in shown }.take(20) }.filter { it.second.isNotEmpty() },
            lists.await(), home.await(),
        )
    }

    companion object {
        private const val FRESH_MS = 10 * 60_000L
        private const val FOR_YOU = 24
    }
}
