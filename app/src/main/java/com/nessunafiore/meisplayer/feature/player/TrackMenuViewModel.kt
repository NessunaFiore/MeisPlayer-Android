package com.nessunafiore.meisplayer.feature.player

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.download.DownloadManager
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.streaming.Radio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Lo que se puede hacer con una canción desde su menú. [appScope] termina el trabajo aunque el menú se cierre. */
class TrackMenuViewModel(
    private val player: PlayerConnection, private val library: LibraryRepository, private val downloads: DownloadManager,
    private val radio: Radio, private val appScope: CoroutineScope,
) : ViewModel() {
    val favorites = library.favorites
    val playlists = library.playlists

    fun play(track: Track) = player.playNow(track)
    fun playNext(track: Track) = player.playNext(track)
    fun enqueue(track: Track) = player.enqueue(listOf(track))
    fun download(track: Track) = downloads.add(listOf(track))
    fun toggleFavorite(track: Track) = library.toggleFavorite(track)
    fun addTo(playlistId: Long, track: Track) = library.addToList(playlistId, listOf(track))
    fun addToNew(name: String, track: Track) { appScope.launch { library.importList(name, listOf(track)) } }
    fun removeFrom(playlistId: Long, track: Track) = library.removeFromList(playlistId, track.id)

    /** Lo que ya se sabe sin mirar los archivos. */
    fun seemsDownloaded(track: Track) = track.videoId?.let(downloads::known) == true
    suspend fun isDownloaded(track: Track) = downloads.has(track)

    /** Radio a partir de una canción. Si ya está sonando, sigue sin cortarse y solo cambia lo que viene después. */
    fun startRadio(track: Track, onError: () -> Unit) {
        appScope.launch {
            val similar = radio.similarTo(track)
            if (similar.isEmpty()) onError() else player.playRadio(track, similar)
        }
    }

    fun shareLink(track: Track): String? = track.link ?: track.youtubeId?.let { "https://music.youtube.com/watch?v=$it" }
}

@Composable
fun trackMenuViewModel() = graphViewModel { TrackMenuViewModel(player, library, downloads, radio, scope) }
