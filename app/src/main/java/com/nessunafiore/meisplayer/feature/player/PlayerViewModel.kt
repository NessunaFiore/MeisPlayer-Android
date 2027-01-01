package com.nessunafiore.meisplayer.feature.player

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.link.LinkTrack
import com.nessunafiore.meisplayer.link.Outlet
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.PlayerConnection

/** Lo que suena y las acciones sobre ello, esté aquí o en la PC; lo comparten todas las pantallas con canciones. */
class PlayerViewModel(private val outlet: Outlet, private val player: PlayerConnection, private val library: LibraryRepository) : ViewModel() {
    val ui = outlet.ui
    val position = outlet.position
    /** La música está en la PC. */
    val away = outlet.away
    /** Lo que hay puesto en este teléfono. */
    val here = player.ui
    val favorites = library.favorites

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) = player.playTracks(tracks, startIndex, shuffle)
    /** Siempre en este teléfono. */
    fun playHere(track: Track) = player.playHere(listOf(track))
    fun playNow(track: Track) = player.playNow(track)
    fun toggle() = outlet.toggle()
    fun next() = outlet.next()
    fun previous() = outlet.previous()
    fun previousTrack() = outlet.previousTrack()
    fun seekTo(ms: Long) = outlet.seekTo(ms)
    fun setShuffle(on: Boolean) = outlet.setShuffle(on)
    fun cycleRepeat() = outlet.cycleRepeat()
    fun clearQueue() = player.clearQueue()
    /** Un archivo que solo está en la PC no se puede guardar aquí. */
    fun toggleFavorite(track: Track) { if (!track.id.startsWith(LinkTrack.AWAY)) library.toggleFavorite(track) }
}

@Composable
fun playerViewModel() = graphViewModel { PlayerViewModel(outlet, player, library) }
