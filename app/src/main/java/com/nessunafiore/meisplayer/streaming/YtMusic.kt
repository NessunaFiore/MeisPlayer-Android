package com.nessunafiore.meisplayer.streaming

import com.nessunafiore.meisplayer.artists.ArtistResult
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.source.MusicCollection
import com.nessunafiore.meisplayer.streaming.source.MusicSource
import com.nessunafiore.meisplayer.streaming.source.SourceId
import org.json.JSONObject
import java.io.IOException

/** Búsqueda, radio, Inicio y colecciones de YouTube Music. */
class YtMusic(private val client: InnerTubeClient, private val isEnabled: () -> Boolean = { true }) : MusicSource {
    override val id = SourceId.YOUTUBE
    override val enabled get() = isEnabled()

    override suspend fun search(query: String) = searchSongs(query)

    /** También sirve para canciones locales: usa la radio de su equivalente en YouTube Music. */
    override fun handles(track: Track) = !track.isAudius

    override suspend fun similarTo(track: Track): List<Track> {
        val id = track.youtubeId
            ?: Matcher.best(track.title, track.artist, track.durationMs, searchSongs("${track.title} ${track.artist}"))?.videoId
            ?: return emptyList()
        return radio(id).filter { it.videoId != id }
    }

    suspend fun searchSongs(query: String): List<Track> {
        val body = JSONObject().put("query", query).put("params", SONGS_FILTER)
        return InnerTubeParser.songsFrom(client.post("search", body))
    }

    /** Artistas con su foto. Va sin cuenta: es un dato público. */
    suspend fun searchArtists(query: String): List<ArtistResult> {
        val body = JSONObject().put("query", query).put("params", ARTISTS_FILTER)
        return InnerTubeParser.artists(client.post("search", body, signed = false))
    }

    /** Radio a partir de una canción (lista mix RDAMVM<id>). */
    suspend fun radio(videoId: String): List<Track> {
        val body = JSONObject().put("videoId", videoId).put("playlistId", "RDAMVM$videoId")
            .put("params", "wAEB").put("isAudioOnly", true)
        return InnerTubeParser.radioTracks(client.post("next", body))
    }

    /** Inicio completo, en el orden de YouTube Music y con sus títulos en [language]. */
    suspend fun home(language: String): List<Shelf> {
        var page = client.post("browse", JSONObject().put("browseId", "FEmusic_home"), language = language)
        val shelves = InnerTubeParser.shelves(page).toMutableList()
        repeat(HOME_PAGES) {
            val token = InnerTubeParser.continuation(page) ?: return shelves
            // Si falla una página siguiente se muestra lo que ya llegó.
            page = try {
                client.post("browse?ctoken=$token&continuation=$token&type=next", JSONObject(), language = language)
            } catch (e: IOException) { return shelves }
            shelves += InnerTubeParser.shelves(page)
        }
        return shelves
    }

    /** Listas guardadas en la cuenta con la sesión y el canal elegidos. */
    suspend fun accountPlaylists(): List<Card> =
        InnerTubeParser.playlists(client.post("browse", JSONObject().put("browseId", "FEmusic_liked_playlists")))

    override fun opens(collectionId: String) = !collectionId.startsWith("audius:")

    override suspend fun collection(collectionId: String, title: String): MusicCollection {
        val root = client.post("browse", JSONObject().put("browseId", collectionId))
        val (name, sub, cover) = InnerTubeParser.header(root)
        return MusicCollection(name, sub, cover, InnerTubeParser.songsFrom(root, sub, cover))
    }

    companion object {
        private const val HOME_PAGES = 3
        private const val SONGS_FILTER = "EgWKAQIIAWoMEA4QChADEAQQCRAF"
        private const val ARTISTS_FILTER = "EgWKAQIgAWoMEA4QChADEAQQCRAF"
    }
}
