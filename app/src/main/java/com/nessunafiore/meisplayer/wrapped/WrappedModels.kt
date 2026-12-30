package com.nessunafiore.meisplayer.wrapped

import com.nessunafiore.meisplayer.model.Track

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
    val totalMinutes: Int,
    val totalPlays: Int,
    val distinctArtists: Int,
    val distinctSongs: Int,
    val topArtists: List<RankedArtist>,
    val topSongs: List<RankedSong>,
    val topPlaylistTracks: List<Track>,
    val artistTrivia: WrappedTrivia?,
    val songTrivia: WrappedTrivia?,
)

data class WrappedState(
    val available: Boolean = false,
    val year: Int = 0,
    val showPopup: Boolean = false,
    val showBanner: Boolean = false,
    val saved: Boolean = false,
    val summary: WrappedSummary? = null,
)
