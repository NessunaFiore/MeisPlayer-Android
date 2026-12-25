package com.nessunafiore.meisplayer.streaming.audius

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.ResolvedStream
import com.nessunafiore.meisplayer.streaming.StreamException
import com.nessunafiore.meisplayer.streaming.source.MusicCollection
import com.nessunafiore.meisplayer.streaming.source.MusicSource
import com.nessunafiore.meisplayer.streaming.source.SourceId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

/**
 * Audius: catálogo abierto con API pública oficial. Sirve la canción completa sin cuenta ni verificación,
 * así que es la fuente principal de Explorar. Su catálogo es de artistas independientes.
 */
class AudiusClient(private val http: OkHttpClient) : MusicSource {
    override val id = SourceId.AUDIUS
    override fun handles(track: Track) = track.isAudius
    override fun opens(collectionId: String) = collectionId.startsWith("audius:")

    private suspend fun get(path: String, vararg query: Pair<String, String>): JSONObject = withContext(Dispatchers.IO) {
        val url = (BASE + path).toHttpUrl().newBuilder().addQueryParameter("app_name", APP)
        query.forEach { (k, v) -> url.addQueryParameter(k, v) }
        val request = Request.Builder().url(url.build()).header("User-Agent", AGENT).build()
        http.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            JSONObject(r.body?.string().orEmpty())
        }
    }

    override suspend fun search(query: String): List<Track> =
        AudiusParser.tracks(get("/tracks/search", "query" to query, "limit" to "30"))

    suspend fun trending(genre: String? = null): List<Track> {
        val query = buildList {
            add("time" to if (genre == null) "week" else "month"); add("limit" to "50")
            if (genre != null) add("genre" to genre)
        }
        return AudiusParser.tracks(get("/tracks/trending", *query.toTypedArray()))
    }

    suspend fun artistTracks(artistId: String): List<Track> =
        AudiusParser.tracks(get("/users/$artistId/tracks", "sort" to "plays", "limit" to "30"))

    suspend fun playlists(): List<AudiusPlaylist> = AudiusParser.playlists(get("/playlists/trending", "limit" to "20"))

    /** Abre "audius:genre:<género>" o "audius:playlist:<id>". */
    override suspend fun collection(collectionId: String, title: String): MusicCollection {
        val value = collectionId.substringAfter(':').substringAfter(':')
        val tracks = if (collectionId.startsWith(GENRE)) trending(value) else AudiusParser.tracks(get("/playlists/$value/tracks"))
        return MusicCollection(title, "Audius", tracks.firstOrNull()?.coverUrl, tracks)
    }

    override suspend fun similarTo(track: Track) = radio(track).filter { it.id != track.id }

    /** Lo más oído del mismo artista intercalado con su género. */
    suspend fun radio(track: Track): List<Track> {
        val same = track.artistId?.let { runCatching { artistTracks(it) }.getOrNull() }.orEmpty().take(10)
        val near = trending(track.genre.ifBlank { null }).shuffled().take(30)
        val mixed = near.chunked(3).flatMapIndexed { i, group -> listOfNotNull(same.getOrNull(i)) + group }
        return (listOf(track) + mixed).distinctBy { it.id }
    }

    /** Sigue la redirección firmada y averigua el tamaño. Un nodo puede fallar: se intenta tres veces. */
    suspend fun resolve(streamId: String): ResolvedStream = withContext(Dispatchers.IO) {
        val id = streamId.removePrefix(Track.AUDIUS_PREFIX)
        val request = Request.Builder().url("$BASE/tracks/$id/stream?app_name=$APP")
            .header("User-Agent", AGENT).header("Range", "bytes=0-0").build()
        var kind = StreamException.Kind.NETWORK
        repeat(ATTEMPTS) { attempt ->
            if (attempt > 0) delay(400L * attempt)
            try {
                http.newCall(request).execute().use { r ->
                    val total = r.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                    if (r.code == 206 && total != null && total > 0) {
                        return@withContext ResolvedStream(
                            r.request.url.toString(), System.currentTimeMillis() + URL_LIFE_MS, total,
                            r.header("Content-Type") ?: "audio/mpeg", AGENT, CHUNK,
                        )
                    }
                    kind = if (r.code in 400..499) StreamException.Kind.UNPLAYABLE else StreamException.Kind.NETWORK
                }
            } catch (e: IOException) {
                kind = StreamException.Kind.NETWORK
            }
        }
        throw StreamException(kind)
    }

    companion object {
        const val GENRE = "audius:genre:"
        const val PLAYLIST = "audius:playlist:"
        private const val BASE = "https://api.audius.co/v1"
        private const val APP = "MeisPlayer"
        private const val AGENT = "MeisPlayer-Android/2.1"
        private const val ATTEMPTS = 3
        private const val CHUNK = 64L * 1024 * 1024
        private const val URL_LIFE_MS = 10 * 60_000L
    }
}
