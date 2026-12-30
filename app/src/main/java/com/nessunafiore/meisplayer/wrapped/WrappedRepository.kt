package com.nessunafiore.meisplayer.wrapped

import android.content.Context
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Calcula y coordina el Wrapped anual 100 % local (ventana Dic 1 – Ene 15 y mínimo de actividad). */
class WrappedRepository(
    context: Context,
    private val scope: CoroutineScope,
    private val dao: WrappedDao,
    private val library: LibraryRepository,
    private val notice: WrappedNotice,
) {
    private val prefs = context.getSharedPreferences("wrapped_prefs", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(WrappedState())
    val state: StateFlow<WrappedState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh(calendar: Calendar = Calendar.getInstance()) {
        scope.launch(Dispatchers.IO) {
            val year = targetYear(calendar) ?: run {
                _state.value = WrappedState()
                return@launch
            }
            val summary = buildSummary(year, dao.yearRows(year))
            if (summary == null) {
                _state.value = WrappedState(available = false, year = year)
                return@launch
            }
            val popupSeen = prefs.getBoolean("popup_$year", false)
            val saved = prefs.getBoolean("saved_$year", false)
            val dismissed = prefs.getBoolean("dismissed_$year", false)
            val notified = prefs.getBoolean("notified_$year", false)
            if (!notified) {
                prefs.edit().putBoolean("notified_$year", true).apply()
                notice.notifyReady(
                    year = year,
                    topArtist = summary.topArtists.firstOrNull()?.name.orEmpty(),
                    otherArtists = (summary.distinctArtists - 1).coerceAtLeast(0),
                )
            }
            _state.value = WrappedState(
                available = true,
                year = year,
                showPopup = !popupSeen,
                showBanner = saved && !dismissed,
                saved = saved,
                summary = summary,
            )
        }
    }

    fun markPopupSeen(year: Int) {
        prefs.edit().putBoolean("popup_$year", true).apply()
        _state.value = _state.value.copy(showPopup = false)
    }

    fun dismissBanner(year: Int) {
        prefs.edit().putBoolean("dismissed_$year", true).apply()
        _state.value = _state.value.copy(showBanner = false)
    }

    /** Integra las escuchas anuales enviadas por la PC vinculada y recalcula el resumen. */
    fun syncFromPc(year: Int, rows: List<WrappedDao.Row>) {
        if (year <= 0 || rows.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            dao.replacePcYear(year, rows)
            refresh()
        }
    }

    /** Guarda la playlist «Tu Top 202X» en Biblioteca -> Listas y activa el banner en Explorar. */
    suspend fun saveTopPlaylist(year: Int, title: String): List<Track> = withContext(Dispatchers.IO) {
        val summary = _state.value.summary ?: buildSummary(year, dao.yearRows(year)) ?: return@withContext emptyList()
        val tracks = summary.topPlaylistTracks
        if (tracks.isEmpty()) return@withContext emptyList()
        library.importList(title, tracks, source = "wrapped:$year")
        prefs.edit()
            .putBoolean("saved_$year", true)
            .putBoolean("popup_$year", true)
            .putBoolean("dismissed_$year", false)
            .apply()
        _state.value = _state.value.copy(showPopup = false, saved = true, showBanner = true)
        tracks
    }

    companion object {
        const val MIN_PLAYS = 30
        const val MIN_SONGS = 15
        private const val TOP_PLAYLIST_SIZE = 25

        /** Disponible del 1 de diciembre (año en curso) al 15 de enero (año anterior). */
        fun targetYear(cal: Calendar): Int? {
            val month = cal.get(Calendar.MONTH)
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val year = cal.get(Calendar.YEAR)
            return when {
                month == Calendar.DECEMBER -> year
                month == Calendar.JANUARY && day <= 15 -> year - 1
                else -> null
            }
        }

        fun buildSummary(year: Int, rawRows: List<WrappedDao.Row>): WrappedSummary? {
            if (rawRows.isEmpty()) return null
            // Combina escuchas del teléfono y de la PC para la misma canción sin duplicarla.
            val mergedMap = LinkedHashMap<String, WrappedDao.Row>()
            for (r in rawRows) {
                val key = mergeKey(r)
                val prev = mergedMap[key]
                if (prev == null) {
                    mergedMap[key] = r
                } else {
                    val preferNew = prev.track.id.startsWith("pc:") && !r.track.id.startsWith("pc:")
                    val chosen = if (preferNew) r else prev
                    mergedMap[key] = chosen.copy(
                        plays = prev.plays + r.plays,
                        durationMs = prev.durationMs + r.durationMs,
                    )
                }
            }
            val rows = mergedMap.values.sortedByDescending { it.plays }
            val totalPlays = rows.sumOf { it.plays }
            val distinctSongs = rows.size
            if (totalPlays < MIN_PLAYS || distinctSongs < MIN_SONGS) return null

            val totalMs = rows.sumOf { r ->
                if (r.durationMs > 0L) r.durationMs else r.plays * (r.track.durationMs.takeIf { it > 0L } ?: 180_000L)
            }
            val topSongs = rows.take(5).map { RankedSong(it.track, it.plays) }
            val topPlaylist = rows.take(TOP_PLAYLIST_SIZE).map { it.track }

            val byArtist = LinkedHashMap<String, MutableList<WrappedDao.Row>>()
            for (r in rows) {
                val main = cleanArtistName(r.artist.ifBlank { r.track.artist })
                if (main.isBlank()) continue
                byArtist.getOrPut(main) { mutableListOf() }.add(r)
            }
            val rankedArtists = byArtist.entries
                .map { (name, list) ->
                    val sample = list.maxBy { it.plays }.track
                    RankedArtist(name, list.sumOf { it.plays }, sample)
                }
                .sortedByDescending { it.plays }

            val topArtists = rankedArtists.take(5)
            val artistTrivia = if (topArtists.size >= 3) {
                val opts = listOf(topArtists[1], topArtists[0], topArtists[2]).map {
                    TriviaOption(it.name, it.name, "", it.sample.coverUrl)
                }
                WrappedTrivia(topArtists[0].name, opts)
            } else null

            val songTrivia = if (topSongs.size >= 3) {
                val opts = listOf(topSongs[1], topSongs[0], topSongs[2]).map {
                    TriviaOption(it.track.id, it.track.title, it.track.artist, it.track.coverUrl)
                }
                WrappedTrivia(topSongs[0].track.id, opts)
            } else null

            return WrappedSummary(
                year = year,
                totalMinutes = (totalMs / 60_000L).toInt().coerceAtLeast(1),
                totalPlays = totalPlays,
                distinctArtists = rankedArtists.size,
                distinctSongs = distinctSongs,
                topArtists = topArtists,
                topSongs = topSongs,
                topPlaylistTracks = topPlaylist,
                artistTrivia = artistTrivia,
                songTrivia = songTrivia,
            )
        }

        private val TOPIC = Regex("\\s*-\\s*(topic|tema|argomento|thema|thème|theme|トピック|주제|тема|主题|主題)\\s*$", RegexOption.IGNORE_CASE)
        private fun cleanArtistName(raw: String): String =
            raw.trim().replace(TOPIC, "").split(',').firstOrNull()?.trim().orEmpty()

        private fun mergeKey(r: WrappedDao.Row): String {
            val vid = r.track.videoId?.takeIf { it.isNotBlank() }
            if (vid != null) return "v:$vid"
            val artist = cleanArtistName(r.artist.ifBlank { r.track.artist }).lowercase()
            return "t:${r.track.title.trim().lowercase()}|$artist"
        }
    }
}
