package com.nessunafiore.meisplayer.download

/** Reconoce enlaces de YouTube y YouTube Music. */
object YtLinks {
    sealed interface Link {
        data class Video(val id: String) : Link
        data class Playlist(val id: String) : Link
        data object Spotify : Link
    }

    private val video = Regex("(?:v=|youtu\\.be/|/shorts/)([A-Za-z0-9_-]{11})")
    private val list = Regex("[?&]list=([A-Za-z0-9_-]+)")

    fun parse(text: String): Link? {
        val t = text.trim()
        if (t.contains("open.spotify.com") || t.startsWith("spotify:")) return Link.Spotify
        if (!t.contains("youtu")) return null
        video.find(t)?.let { return Link.Video(it.groupValues[1]) }
        list.find(t)?.let { return Link.Playlist(it.groupValues[1]) }
        return null
    }
}
