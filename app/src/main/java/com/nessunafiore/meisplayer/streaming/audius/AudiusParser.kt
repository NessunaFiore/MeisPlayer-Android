package com.nessunafiore.meisplayer.streaming.audius

import com.nessunafiore.meisplayer.core.util.objects
import com.nessunafiore.meisplayer.model.Track
import org.json.JSONObject

data class AudiusPlaylist(val id: String, val title: String, val author: String, val cover: String?)

object AudiusParser {
    private fun text(o: JSONObject?, key: String): String = if (o == null || o.isNull(key)) "" else o.optString(key)

    private fun cover(o: JSONObject): String? {
        val art = o.optJSONObject("artwork") ?: return null
        return listOf("480x480", "1000x1000", "150x150").map { text(art, it) }.firstOrNull { it.startsWith("https://") }
    }

    /** Solo lo que se puede oír entero sin pagar: fuera las pistas de acceso restringido. */
    private fun playable(o: JSONObject): Boolean =
        o.optBoolean("is_streamable", true) && !o.optBoolean("is_stream_gated") && !o.optBoolean("is_delete") &&
            o.optJSONObject("access")?.optBoolean("stream", true) != false

    fun tracks(root: JSONObject): List<Track> = root.optJSONArray("data")?.objects().orEmpty().filter(::playable).mapNotNull { o ->
        val id = text(o, "id").ifBlank { return@mapNotNull null }
        val user = o.optJSONObject("user")
        Track(
            id = "audius:$id", title = text(o, "title"), artist = text(user, "name"),
            durationMs = o.optLong("duration") * 1000, videoId = Track.AUDIUS_PREFIX + id, coverUrl = cover(o),
            genre = text(o, "genre"), artistId = text(user, "id").ifBlank { null },
            // El artista decide si su canción se puede descargar.
            downloadable = o.optBoolean("is_downloadable") && !o.optBoolean("is_download_gated"),
            link = text(o, "permalink").ifBlank { null }?.let { "https://audius.co$it" },
        )
    }

    fun playlists(root: JSONObject): List<AudiusPlaylist> = root.optJSONArray("data")?.objects().orEmpty()
        .filter { !it.optBoolean("is_stream_gated") }
        .mapNotNull { o ->
            val id = text(o, "id").ifBlank { return@mapNotNull null }
            AudiusPlaylist(id, text(o, "playlist_name"), text(o.optJSONObject("user"), "name"), cover(o))
        }
}
