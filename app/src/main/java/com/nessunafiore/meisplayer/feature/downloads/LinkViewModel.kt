package com.nessunafiore.meisplayer.feature.downloads

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.download.DownloadManager
import com.nessunafiore.meisplayer.download.YtLinks
import com.nessunafiore.meisplayer.feature.spotify.text
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.spotify.FoundList
import com.nessunafiore.meisplayer.spotify.SpotifyImporter
import com.nessunafiore.meisplayer.spotify.spotifyProblem
import com.nessunafiore.meisplayer.streaming.YtMusic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Del enlace pegado a las canciones listas para descargar. [appScope] guarda la lista aunque se cierre la pantalla. */
class LinkViewModel(
    private val yt: YtMusic, private val downloads: DownloadManager, private val spotify: SpotifyImporter,
    private val library: LibraryRepository, private val appScope: CoroutineScope,
) : ViewModel() {
    var link by mutableStateOf("")
    var loading by mutableStateOf(false)
        private set
    private var found by mutableStateOf<FoundList?>(null)
    val tracks: List<Track> get() = found?.tracks.orEmpty()

    /** [onProblem] recibe el mensaje que hay que mostrar. */
    fun fetch(onProblem: (Int) -> Unit) {
        val target = YtLinks.parse(link) ?: return onProblem(R.string.downloads_linkHint)
        val typed = link
        val fromSpotify = target == YtLinks.Link.Spotify
        loading = true
        found = null
        viewModelScope.launch {
            try { found = if (fromSpotify) spotify.find(typed) else read(target) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { onProblem(if (fromSpotify) e.spotifyProblem().text() else R.string.state_errorText) }
            finally { loading = false }
        }
    }

    private suspend fun read(target: YtLinks.Link): FoundList = when (target) {
        is YtLinks.Link.Video -> FoundList("", null, listOf(yt.radio(target.id).firstOrNull { it.videoId == target.id } ?: Track.stream(target.id, target.id, "", "", 0, null)))
        is YtLinks.Link.Playlist -> "VL${target.id}".let { id -> yt.collection(id, "").let { FoundList(it.title, id, it.tracks) } }
        YtLinks.Link.Spotify -> FoundList("", null, emptyList())
    }

    fun download() {
        val chosen = found ?: return
        downloads.add(chosen.tracks)
        if (chosen.listId != null) appScope.launch { library.importList(chosen.name.ifBlank { "YouTube" }, chosen.tracks, chosen.listId) }
        found = null
        link = ""
    }
}
