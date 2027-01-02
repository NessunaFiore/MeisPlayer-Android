package com.nessunafiore.meisplayer.streaming

import com.nessunafiore.meisplayer.artists.ArtistResult
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.source.FoundLists
import com.nessunafiore.meisplayer.streaming.source.MusicCollection
import com.nessunafiore.meisplayer.streaming.source.MusicSource
import com.nessunafiore.meisplayer.streaming.source.SourceId
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.IOException

/** Búsqueda, radio, Inicio y colecciones de YouTube Music. */
class YtMusic(private val client: InnerTubeClient, private val language: () -> String = { "es" }) : MusicSource {
    override val id = SourceId.YOUTUBE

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

    override suspend fun searchLists(query: String): FoundLists = coroutineScope {
        val artists = async { found(query, ARTISTS_FILTER, ARTIST) }
        val playlists = async { found(query, PLAYLISTS_FILTER, "VL") }
        val albums = async { found(query, ALBUMS_FILTER, "MPRE") }
        FoundLists(artists.await(), alternate(playlists.await(), albums.await()))
    }

    /** Una fila que falla o tarda se queda vacía: las canciones importan más. */
    private suspend fun found(query: String, filter: String, prefix: String): List<Card> = try {
        withTimeoutOrNull(LISTS_MS) {
            InnerTubeParser.found(client.post("search", JSONObject().put("query", query).put("params", filter), language = language()), prefix).take(LISTS_EACH)
        }.orEmpty()
    } catch (e: IOException) { emptyList() }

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

    /** Solo los discos de un artista, por su identificador. */
    suspend fun discography(artistId: String): List<Shelf> =
        InnerTubeParser.discography(client.post("browse", JSONObject().put("browseId", artistId), language = language()))

    override fun opens(collectionId: String) = !collectionId.startsWith("audius:")

    override suspend fun collection(collectionId: String, title: String): MusicCollection {
        val root = client.post("browse", JSONObject().put("browseId", collectionId), language = language())
        val (name, sub, cover) = InnerTubeParser.header(root)
        if (collectionId.startsWith(ARTIST)) {
            // Si la lista larga falla, quedan las más escuchadas.
            val all = try {
                InnerTubeParser.allSongsOf(root)?.let { client.post("browse", JSONObject().put("browseId", it)) }
            } catch (e: IOException) { null }
            val songs = all?.let { InnerTubeParser.songsFrom(it, name, cover) }.orEmpty()
            return MusicCollection(name, "", cover, songs.ifEmpty { InnerTubeParser.songsFrom(root, name, cover) }.take(ARTIST_SONGS), InnerTubeParser.discography(root), InnerTubeParser.about(root))
        }
        return MusicCollection(name, sub, cover, InnerTubeParser.songsFrom(root, sub, cover))
    }

    companion object {
        private const val HOME_PAGES = 3
        private const val LISTS_MS = 4_000L
        private const val LISTS_EACH = 10
        private const val ARTIST = "UC"
        private const val ARTIST_SONGS = 10
        private const val ALBUMS_FILTER = "EgWKAQIYAWoKEAkQChAFEAMQBA=="
        private const val PLAYLISTS_FILTER = "EgeKAQQoAEABagoQCRAKEAUQAxAE"

        /** Uno de cada: así se ven las dos clases sin deslizar la fila. */
        fun <T> alternate(first: List<T>, second: List<T>): List<T> =
            (0 until maxOf(first.size, second.size)).flatMap { listOfNotNull(first.getOrNull(it), second.getOrNull(it)) }

        private const val SONGS_FILTER = "EgWKAQIIAWoMEA4QChADEAQQCRAF"
        private const val ARTISTS_FILTER = "EgWKAQIgAWoMEA4QChADEAQQCRAF"
    }
}
