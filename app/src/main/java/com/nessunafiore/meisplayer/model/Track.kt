package com.nessunafiore.meisplayer.model

import org.json.JSONObject

/**
 * Pista de la biblioteca local ("local:<id>") o de streaming ("ytmusic:<videoId>", "audius:<id>").
 * Equivale al Track del escritorio (AGENT.md, contratos IPC).
 */
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0,
    val uri: String? = null,
    val videoId: String? = null,
    val coverUrl: String? = null,
    val folder: String = "",
    val addedAt: Long = 0,
    val genre: String = "",
    val artistId: String? = null,
    val downloadable: Boolean = true,
    val link: String? = null,
) {
    val isLocal get() = uri != null
    val isAudius get() = videoId?.startsWith(AUDIUS_PREFIX) == true
    /** Id de YouTube, o null si la pista es de otra fuente. */
    val youtubeId get() = videoId?.takeUnless { isAudius }
    val isStream get() = videoId != null && uri == null
    /** Era un archivo de otro equipo: aquí aún no se sabe qué reproducir. */
    val isLost get() = videoId == null && uri == null

    fun toJson(): String = JSONObject().apply {
        put("id", id); put("title", title); put("artist", artist); put("album", album)
        put("durationMs", durationMs); put("uri", uri); put("videoId", videoId); put("coverUrl", coverUrl)
        put("genre", genre); put("artistId", artistId); put("downloadable", downloadable); put("link", link)
    }.toString()

    companion object {
        /** Prefijo del id de stream de Audius; los de YouTube nunca llevan punto. */
        const val AUDIUS_PREFIX = "audius."

        fun streamId(videoId: String) = "ytmusic:$videoId"

        fun stream(videoId: String, title: String, artist: String, album: String, durationMs: Long, cover: String?) =
            Track(streamId(videoId), title, artist, album, durationMs, null, videoId, cover)

        fun fromJson(text: String): Track? = runCatching {
            val o = JSONObject(text)
            Track(
                id = o.getString("id"), title = o.getString("title"), artist = o.optString("artist"),
                album = o.optString("album"), durationMs = o.optLong("durationMs"),
                uri = o.optString("uri").takeIf { it.isNotEmpty() && it != "null" },
                videoId = o.optString("videoId").takeIf { it.isNotEmpty() && it != "null" },
                coverUrl = o.optString("coverUrl").takeIf { it.isNotEmpty() && it != "null" },
                genre = o.optString("genre"), downloadable = o.optBoolean("downloadable", true),
                artistId = o.optString("artistId").takeIf { it.isNotEmpty() && it != "null" },
                link = o.optString("link").takeIf { it.isNotEmpty() && it != "null" },
            )
        }.getOrNull()
    }
}

/** [artist]: el de su primera canción, para mostrarlo en los álbumes. */
data class Playlist(
    val id: Long, val name: String, val count: Int, val isFavorites: Boolean = false, val cover: String? = null, val source: String? = null,
    val artist: String = "",
) {
    /** Álbum de YouTube Music guardado: se muestra con los álbumes, no con las playlists. */
    val isAlbum get() = source?.startsWith("MPRE") == true
    val isSpotify get() = source?.startsWith("spotify:") == true
}

enum class RepeatMode { OFF, ALL, ONE }
