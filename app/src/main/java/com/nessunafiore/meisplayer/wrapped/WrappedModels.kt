package com.nessunafiore.meisplayer.wrapped

import com.nessunafiore.meisplayer.model.Track

/** Periodo de Wrapped: `quarter = 0` es el resumen anual; `1..3` son las temporadas trimestrales. */
data class WrappedPeriod(val year: Int, val quarter: Int = 0) {
    val isAnnual get() = quarter == 0
    val key get() = if (isAnnual) year.toString() else "${year}-Q$quarter"
}

data class RankedSong(val track: Track, val plays: Int)

data class RankedArtist(val name: String, val plays: Int, val sample: Track)

data class WrappedTrivia(
    val correctId: String,
    val options: List<TriviaOption>,
)

data class TriviaOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val coverUrl: String?,
)

data class WrappedSummary(
    val year: Int,
    val quarter: Int = 0,
    val totalMinutes: Int,
    val totalPlays: Int,
    val distinctArtists: Int,
    val distinctSongs: Int,
    val topArtists: List<RankedArtist>,
    val topSongs: List<RankedSong>,
    val topPlaylistTracks: List<Track>,
    val artistTrivia: WrappedTrivia?,
    val songTrivia: WrappedTrivia?,
) {
    val period get() = WrappedPeriod(year, quarter)
    val isAnnual get() = quarter == 0
}

data class WrappedState(
    val available: Boolean = false,
    val year: Int = 0,
    val quarter: Int = 0,
    val showPopup: Boolean = false,
    val showBanner: Boolean = false,
    val saved: Boolean = false,
    val summary: WrappedSummary? = null,
) {
    val period get() = WrappedPeriod(year, quarter)
}
