package com.nessunafiore.meisplayer.sync

import com.nessunafiore.meisplayer.model.Track
import org.json.JSONArray
import org.json.JSONObject

/** Translates between this app's [Track] and the desktop's, which is what travels. */
object SharedTrack {
    /** Null for a song that only exists as a file on this device. File paths never travel. */
    fun from(track: Track): JSONObject? {
        val video = track.youtubeId?.takeIf { track.uri == null } ?: return null
        return JSONObject()
            .put("id", Track.streamId(video))
            .put("ref", JSONObject().put("kind", "stream").put("videoId", video))
            .put("title", track.title)
            .put("artists", JSONArray(listOf(track.artist)))
            .put("album", track.album.ifEmpty { null } ?: JSONObject.NULL)
            .put("durationMs", if (track.durationMs > 0) track.durationMs else JSONObject.NULL)
            .put("coverUrl", track.coverUrl?.takeIf { it.startsWith("https://") } ?: JSONObject.NULL)
            .put("coverKey", JSONObject.NULL)
    }

    fun toTrack(shared: JSONObject): Track? {
        val video = shared.optJSONObject("ref")?.takeIf { it.optString("kind") == "stream" }
            ?.optString("videoId")?.takeIf { it.isNotEmpty() } ?: return null
        fun text(key: String) = if (shared.isNull(key)) "" else shared.optString(key)
        val artists = shared.optJSONArray("artists")
        return Track.stream(
            video, text("title"),
            artists?.let { a -> (0 until a.length()).joinToString(", ") { a.getString(it) } }.orEmpty(),
            text("album"), shared.optLong("durationMs"), text("coverUrl").takeIf { it.startsWith("https://") },
        )
    }
}
