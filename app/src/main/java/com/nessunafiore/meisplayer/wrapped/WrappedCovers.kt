package com.nessunafiore.meisplayer.wrapped

import com.nessunafiore.meisplayer.link.LinkTrack
import com.nessunafiore.meisplayer.link.LostTracks
import com.nessunafiore.meisplayer.model.Track

/** Las canciones que en la PC son archivos llegan sin imagen: se buscan para que Wrapped muestre su portada y su artista. */
class WrappedCovers(private val save: (Track) -> Unit, private val find: suspend (List<LinkTrack>) -> List<Result<Track?>>) {
    /** Las que no existen no se vuelven a buscar hasta abrir otra vez la app; sin conexión, sí. */
    private val missing = HashSet<String>()

    /** Cuántas consiguieron imagen. */
    suspend fun fill(summary: WrappedSummary): Int {
        val bare = bare(summary).filter { it.id !in missing }
        if (bare.isEmpty()) return 0
        return bare.zip(find(bare.map(LinkTrack::of))).count { (track, answer) ->
            val cover = answer.getOrNull()?.let(::cover)
            if (cover != null) save(LostTracks.complete(track, answer.getOrThrow()!!).copy(coverUrl = cover)) else if (answer.isSuccess) missing += track.id
            cover != null
        }
    }

    companion object {
        /** Solo lo que se ve en pantalla. */
        fun bare(s: WrappedSummary): List<Track> =
            (s.topArtists.map { it.sample } + s.topSongs.map { it.track } + s.topPlaylistTracks).filter { it.coverUrl == null }.distinctBy { it.id }

        private fun cover(found: Track) = found.coverUrl ?: found.youtubeId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
    }
}
