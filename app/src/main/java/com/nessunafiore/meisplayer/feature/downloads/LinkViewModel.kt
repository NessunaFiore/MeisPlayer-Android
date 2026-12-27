package com.nessunafiore.meisplayer.feature.downloads

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.core.util.load
import com.nessunafiore.meisplayer.download.DownloadManager
import com.nessunafiore.meisplayer.download.YtLinks
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.spotify.SpotifyImporter
import com.nessunafiore.meisplayer.streaming.YtMusic
import kotlinx.coroutines.launch

/** Del enlace pegado a las canciones listas para descargar. */
class LinkViewModel(private val yt: YtMusic, private val downloads: DownloadManager, private val spotify: SpotifyImporter) : ViewModel() {
    enum class Problem { INVALID, SPOTIFY, FAILED }

    var link by mutableStateOf("")
    var loading by mutableStateOf(false)
        private set
    var tracks by mutableStateOf<List<Track>>(emptyList())
        private set

    fun fetch(onProblem: (Problem) -> Unit) {
        val target = YtLinks.parse(link) ?: return onProblem(Problem.INVALID)
        val typed = link
        loading = true
        viewModelScope.launch {
            when (val found = load { if (target == YtLinks.Link.Spotify) spotify.find(typed) else tracksOf(target) }) {
                is Load.Done -> tracks = found.data
                else -> { tracks = emptyList(); onProblem(if (target == YtLinks.Link.Spotify) Problem.SPOTIFY else Problem.FAILED) }
            }
            loading = false
        }
    }

    private suspend fun tracksOf(target: YtLinks.Link): List<Track> = when (target) {
        is YtLinks.Link.Video -> listOf(yt.radio(target.id).firstOrNull { it.videoId == target.id } ?: Track.stream(target.id, target.id, "", "", 0, null))
        is YtLinks.Link.Playlist -> yt.collection("VL${target.id}", "").tracks
        else -> emptyList()
    }

    fun download() { downloads.add(tracks); tracks = emptyList(); link = "" }
}
