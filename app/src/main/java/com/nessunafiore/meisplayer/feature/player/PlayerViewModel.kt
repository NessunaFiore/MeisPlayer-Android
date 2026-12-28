package com.nessunafiore.meisplayer.feature.player

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.PlayerConnection

/** Lo que suena y las acciones sobre ello; lo comparten todas las pantallas con canciones. */
class PlayerViewModel(private val player: PlayerConnection, private val library: LibraryRepository) : ViewModel() {
    val ui = player.ui
    val position = player.position
    val favorites = library.favorites

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) = player.playTracks(tracks, startIndex, shuffle)
    fun playNow(track: Track) = player.playNow(track)
    fun toggle() = player.toggle()
    fun next() = player.next()
    fun previous() = player.previous()
    fun previousTrack() = player.previousTrack()
    fun seekTo(ms: Long) = player.seekTo(ms)
    fun setShuffle(on: Boolean) = player.setShuffle(on)
    fun cycleRepeat() = player.cycleRepeat()
    fun clearQueue() = player.clearQueue()
    fun toggleFavorite(track: Track) = library.toggleFavorite(track)
}

@Composable
fun playerViewModel() = graphViewModel { PlayerViewModel(player, library) }
