package com.nessunafiore.meisplayer.taste

import kotlinx.coroutines.flow.first
import com.nessunafiore.meisplayer.artists.ArtistNames
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.Radio
import com.nessunafiore.meisplayer.streaming.YtMusic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Lo recomendado a partir de lo que se escucha. */
data class Recommendations(
    val songs: List<Track> = emptyList(), val albums: List<AlbumPick.Online> = emptyList(),
    /** Artistas de los que salió, del más al menos escuchado. */
    val artists: List<String> = emptyList(),
    val at: Long = 0, val loading: Boolean = false,
) {
    fun toJson(): String = JSONObject().put("at", at).put("artists", JSONArray(artists)).put("songs", JSONArray(songs.map { it.toJson() })).put(
        "albums", JSONArray(albums.map { JSONObject().put("id", it.browseId).put("title", it.title).put("artist", it.artist).put("cover", it.cover) }),
    ).toString()

    companion object {
        fun fromJson(text: String?): Recommendations = runCatching {
            val o = JSONObject(text ?: return Recommendations())
            val songs = o.getJSONArray("songs"); val albums = o.getJSONArray("albums"); val artists = o.getJSONArray("artists")
            Recommendations(
                (0 until songs.length()).mapNotNull { Track.fromJson(songs.getString(it)) },
                (0 until albums.length()).map { i -> albums.getJSONObject(i).let { AlbumPick.Online(it.getString("id"), it.getString("title"), it.optString("artist"), it.optString("cover").ifEmpty { null }) } },
                (0 until artists.length()).map(artists::getString), o.getLong("at"),
            )
        }.getOrDefault(Recommendations())
    }
}

/**
 * Canciones parecidas a las del artista más escuchado, con la radio de siempre, y discos de los primeros artistas. Se
 * guarda en el teléfono y solo se vuelve a pedir pasado medio día o si cambian los gustos.
 */
class RecommendationRepository(
    private val scope: CoroutineScope, private val taste: TasteRepository, private val library: LibraryRepository,
    private val radio: Radio, private val yt: YtMusic, private val settings: SettingsStore,
) {
    private val _state = MutableStateFlow(Recommendations.fromJson(settings.getString(KEY)))
    val state: StateFlow<Recommendations> = _state.asStateFlow()
    private var job: Job? = null

    @Synchronized
    fun refresh(force: Boolean = false): Job? {
        if (job?.isActive == true) return job
        job = scope.launch { renew(force) }
        return job
    }

    private suspend fun renew(force: Boolean) {
        // Hasta que se lee la biblioteca parecería vacía.
        library.version.first { it > 0 }
        val heard = taste.load().artists
        val artists = TopArtists.of(heard, library.songs.value).map { ArtistNames.main(it.artist) }.distinct().take(ARTISTS)
        val last = _state.value
        // Con el historial borrado no queda nada de lo que se había aprendido.
        if (artists.isEmpty()) { if (last != Recommendations()) keep(Recommendations()); return }
        val age = System.currentTimeMillis() - last.at
        val cleared = heard.isEmpty() && last.songs.isNotEmpty()
        val due = cleared || age > FRESH_MS || (age > PAUSE_MS && artists.toSet() != last.artists.toSet())
        if (!force && !due) return
        _state.value = last.copy(loading = true, songs = if (cleared) emptyList() else last.songs)
        try {
            val known = heard.mapTo(HashSet()) { it.id }
            val songs = heard.firstOrNull()?.let { radio.similarTo(it) }.orEmpty().filter { it.id !in known }.take(SONGS)
            val albums = HomePicks.alternate(*artists.map { discs(it) }.toTypedArray())
            // Sin conexión se conserva lo anterior y se prueba otra vez la próxima vez.
            if (albums.isEmpty() && songs.none { it.isStream }) _state.value = last.copy(songs = if (cleared) songs else last.songs.ifEmpty { songs }, loading = false)
            else keep(Recommendations(songs, albums, artists, System.currentTimeMillis()))
        } finally {
            if (_state.value.loading) _state.value = _state.value.copy(loading = false)
        }
    }

    private suspend fun discs(artist: String): List<AlbumPick.Online> = try {
        ArtistNames.page(artist, yt.searchArtists(artist))?.let { page -> yt.discography(page.id).flatMap { it.cards }.mapNotNull { HomePicks.online(it, page.name) } }.orEmpty().take(EACH)
    } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }

    private fun keep(next: Recommendations) {
        _state.value = next
        settings.putString(KEY, next.toJson())
    }

    private companion object {
        const val KEY = "homePicks"
        const val ARTISTS = 3
        const val EACH = 5
        const val SONGS = 20
        const val FRESH_MS = 12 * 3600_000L
        const val PAUSE_MS = 30 * 60_000L
    }
}
