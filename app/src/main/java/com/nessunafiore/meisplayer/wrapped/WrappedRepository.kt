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

/** Calcula y coordina los Wrapped por temporada (Q1–Q3) y el Recap anual (Dic 1 – Ene 15). */
class WrappedRepository(
    context: Context,
    private val scope: CoroutineScope,
    private val dao: WrappedDao,
    private val library: LibraryRepository,
    private val notice: WrappedNotice,
    private val covers: WrappedCovers,
) {
    private val prefs = context.getSharedPreferences("wrapped_prefs", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(WrappedState())
    val state: StateFlow<WrappedState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh(calendar: Calendar = Calendar.getInstance()) {
        scope.launch(Dispatchers.IO) {
            val period = targetPeriod(calendar) ?: run {
                _state.value = WrappedState()
                return@launch
            }
            val rows = if (period.isAnnual) dao.yearRows(period.year) else dao.quarterRows(period.year, period.quarter)
            val summary = buildSummary(period.year, rows, period.quarter)
            if (summary == null) {
                _state.value = WrappedState(available = false, year = period.year, quarter = period.quarter)
                return@launch
            }
            val k = period.key
            val popupSeen = prefs.getBoolean("popup_$k", false)
            val saved = prefs.getBoolean("saved_$k", false)
            val dismissed = prefs.getBoolean("dismissed_$k", false)
            val notified = prefs.getBoolean("notified_$k", false)
            if (!notified) {
                prefs.edit().putBoolean("notified_$k", true).apply()
                notice.notifyReady(
                    period = period,
                    topArtist = summary.topArtists.firstOrNull()?.name.orEmpty(),
                    otherArtists = (summary.distinctArtists - 1).coerceAtLeast(0),
                )
            }
            _state.value = WrappedState(
                available = true,
                year = period.year,
                quarter = period.quarter,
                showPopup = !popupSeen,
                showBanner = saved && !dismissed,
                saved = saved,
                summary = summary,
            )
            // Lo de arriba ya se ve; las imágenes que faltaban aparecen al encontrarlas.
            if (covers.fill(summary) > 0) {
                val full = buildSummary(period.year, if (period.isAnnual) dao.yearRows(period.year) else dao.quarterRows(period.year, period.quarter), period.quarter)
                if (full != null) _state.value = _state.value.copy(summary = full)
            }
        }
    }

    fun markPopupSeen(period: WrappedPeriod) {
        prefs.edit().putBoolean("popup_${period.key}", true).apply()
        _state.value = _state.value.copy(showPopup = false)
    }

    fun dismissBanner(period: WrappedPeriod) {
        prefs.edit().putBoolean("dismissed_${period.key}", true).apply()
        _state.value = _state.value.copy(showBanner = false)
    }

    /** Integra las escuchas anuales o trimestrales enviadas por la PC vinculada y recalcula el resumen. */
    fun syncFromPc(year: Int, quarter: Int, rows: List<WrappedDao.Row>) {
        if (year <= 0 || quarter !in 0..4 || rows.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            dao.replacePcPeriod(year, quarter, rows)
            refresh()
        }
    }

    /** Guarda la playlist del periodo en Biblioteca -> Listas y activa el banner en Explorar. */
    suspend fun saveTopPlaylist(period: WrappedPeriod, title: String): List<Track> = withContext(Dispatchers.IO) {
        val current = _state.value.summary?.takeIf { it.period == period }
        val summary = current ?: buildSummary(
            period.year,
            if (period.isAnnual) dao.yearRows(period.year) else dao.quarterRows(period.year, period.quarter),
            period.quarter,
        ) ?: return@withContext emptyList()
        val tracks = summary.topPlaylistTracks
        if (tracks.isEmpty()) return@withContext emptyList()
        library.importList(title, tracks, source = "wrapped:${period.key}")
        prefs.edit()
            .putBoolean("saved_${period.key}", true)
            .putBoolean("popup_${period.key}", true)
            .putBoolean("dismissed_${period.key}", false)
            .apply()
        _state.value = _state.value.copy(showPopup = false, saved = true, showBanner = true)
        tracks
    }

    companion object {
        const val MIN_PLAYS = 30
        const val MIN_SONGS = 15
        const val MIN_QUARTER_PLAYS = 15
        const val MIN_QUARTER_SONGS = 8
        private const val TOP_PLAYLIST_SIZE = 25

        /**
         * Ventanas de lanzamiento:
         * - Q1 (Ene–Mar): 1 al 15 de abril
         * - Q2 (Abr–Jun): 1 al 15 de julio
         * - Q3 (Jul–Sep): 1 al 15 de octubre
         * - Anual (todo el año, incluyendo Q4): 1 de diciembre al 15 de enero
         */
        fun targetPeriod(cal: Calendar): WrappedPeriod? {
            val month = cal.get(Calendar.MONTH)
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val year = cal.get(Calendar.YEAR)
            return when {
                month == Calendar.DECEMBER -> WrappedPeriod(year, 0)
                month == Calendar.JANUARY && day <= 15 -> WrappedPeriod(year - 1, 0)
                month == Calendar.APRIL && day <= 15 -> WrappedPeriod(year, 1)
                month == Calendar.JULY && day <= 15 -> WrappedPeriod(year, 2)
                month == Calendar.OCTOBER && day <= 15 -> WrappedPeriod(year, 3)
                else -> null
            }
        }

        /** Conservado por compatibilidad con pruebas existentes del periodo anual. */
        fun targetYear(cal: Calendar): Int? = targetPeriod(cal)?.takeIf { it.isAnnual }?.year

        fun buildSummary(year: Int, rawRows: List<WrappedDao.Row>, quarter: Int = 0): WrappedSummary? {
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
            val minPlays = if (quarter == 0) MIN_PLAYS else MIN_QUARTER_PLAYS
            val minSongs = if (quarter == 0) MIN_SONGS else MIN_QUARTER_SONGS
            if (totalPlays < minPlays || distinctSongs < minSongs) return null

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
            // Las trivias son exclusivas del Recap anual para mantener ágiles las temporadas trimestrales.
            val artistTrivia = if (quarter == 0 && topArtists.size >= 3) {
                val opts = listOf(topArtists[1], topArtists[0], topArtists[2]).map {
                    TriviaOption(it.name, it.name, "", it.sample.coverUrl)
                }
                WrappedTrivia(topArtists[0].name, opts)
            } else null

            val songTrivia = if (quarter == 0 && topSongs.size >= 3) {
                val opts = listOf(topSongs[1], topSongs[0], topSongs[2]).map {
                    TriviaOption(it.track.id, it.track.title, it.track.artist, it.track.coverUrl)
                }
                WrappedTrivia(topSongs[0].track.id, opts)
            } else null

            return WrappedSummary(
                year = year,
                quarter = quarter,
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
