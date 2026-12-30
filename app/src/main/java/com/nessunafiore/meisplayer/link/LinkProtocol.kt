package com.nessunafiore.meisplayer.link

import com.nessunafiore.meisplayer.core.util.objects
import com.nessunafiore.meisplayer.model.Track
import org.json.JSONArray
import org.json.JSONObject

/** Canción tal como viaja: sin rutas del teléfono. Mismos nombres que link/protocol.rs. */
data class LinkTrack(
    val title: String, val artists: List<String>, val album: String?, val durationMs: Long, val coverUrl: String?, val videoId: String?,
    val audiusId: String? = null,
) {
    val artist get() = artists.joinToString(", ")

    fun toJson(): JSONObject = JSONObject().put("title", title).put("artists", JSONArray(artists)).put("album", album ?: JSONObject.NULL)
        .put("durationMs", if (durationMs > 0) durationMs else JSONObject.NULL)
        .put("coverUrl", coverUrl ?: JSONObject.NULL).put("videoId", videoId ?: JSONObject.NULL).put("audiusId", audiusId ?: JSONObject.NULL)

    companion object {
        private val VIDEO = Regex("[A-Za-z0-9_-]{11}")
        private val AUDIUS = Regex("[A-Za-z0-9]{1,24}")

        fun of(t: Track) = LinkTrack(
            t.title, listOf(t.artist).filter { it.isNotBlank() }, t.album.ifBlank { null }, t.durationMs,
            t.coverUrl?.takeIf { it.startsWith("https://") }, t.youtubeId,
            t.videoId?.takeIf { t.isAudius }?.removePrefix(Track.AUDIUS_PREFIX),
        )

        fun fromJson(o: JSONObject) = LinkTrack(
            o.optString("title"), o.optJSONArray("artists")?.let { a -> List(a.length()) { a.optString(it) } }.orEmpty(),
            o.text("album"), o.optLong("durationMs", 0), o.text("coverUrl")?.takeIf { it.startsWith("https://") },
            o.text("videoId")?.takeIf(VIDEO::matches), o.text("audiusId")?.takeIf(AUDIUS::matches),
        )
    }
}

private fun JSONObject.text(key: String) = if (isNull(key)) null else optString(key).ifEmpty { null }

data class Playback(
    val track: LinkTrack? = null, val playing: Boolean = false, val loading: Boolean = false,
    val positionMs: Long = 0, val durationMs: Long = 0, val volume: Float = 0f,
    /** Dirección de la party abierta en ese dispositivo. */
    val party: String? = null,
) {
    fun toJson(): JSONObject = JSONObject().put("track", track?.toJson() ?: JSONObject.NULL).put("playing", playing).put("loading", loading)
        .put("positionMs", positionMs).put("durationMs", if (durationMs > 0) durationMs else JSONObject.NULL).put("volume", volume.toDouble()).put("party", party ?: JSONObject.NULL)

    companion object {
        fun fromJson(o: JSONObject) = Playback(
            o.optJSONObject("track")?.let(LinkTrack::fromJson), o.optBoolean("playing"), o.optBoolean("loading"),
            o.optLong("positionMs", 0), o.optLong("durationMs", 0), o.optDouble("volume", 0.0).toFloat(), o.text("party")?.takeIf { it.startsWith("http://") },
        )
    }
}

enum class Action(val id: String) {
    PLAY("play"), PAUSE("pause"), NEXT("next"), PREVIOUS("previous"),
    /** Milisegundos. */
    SEEK("seek"),
    /** De 0 a 1. */
    VOLUME("volume"),
    /** Posición dentro de las siguientes. */
    JUMP("jump"),
}

sealed interface Message {
    data object Ping : Message
    data object Pull : Message
    data object Refused : Message
    data class State(val playback: Playback) : Message
    data class Upcoming(val tracks: List<LinkTrack>) : Message
    data class Command(val action: Action, val value: Double? = null) : Message
    data class Transfer(val tracks: List<LinkTrack>, val positionMs: Long, val playing: Boolean) : Message
    data class WrappedSync(val year: Int, val quarter: Int = 0, val entries: List<WrappedSyncItem>) : Message
    data class OpenWrapped(val year: Int) : Message

    fun toJson(): JSONObject = when (this) {
        Ping -> type("ping")
        Pull -> type("pull")
        Refused -> type("refused")
        is State -> type("state").put("playback", playback.toJson())
        is Upcoming -> type("upcoming").put("tracks", list(tracks))
        is Command -> type("command").put("action", action.id).put("value", value ?: JSONObject.NULL)
        is Transfer -> type("transfer").put("tracks", list(tracks)).put("positionMs", positionMs).put("playing", playing)
        is WrappedSync -> type("wrappedSync").put("year", year).put("quarter", quarter).put("entries", JSONArray(entries.map { it.toJson() }))
        is OpenWrapped -> type("openWrapped").put("year", year)
    }

    companion object {
        private fun type(name: String) = JSONObject().put("type", name)
        private fun list(tracks: List<LinkTrack>) = JSONArray(tracks.map { it.toJson() })
        private fun tracks(o: JSONObject) = o.optJSONArray("tracks")?.objects()?.map(LinkTrack::fromJson).orEmpty()

        /** Null si es un mensaje que esta versión no conoce. */
        fun fromJson(o: JSONObject): Message? = when (o.optString("type")) {
            "ping", "hello" -> Ping
            "pull" -> Pull
            "refused" -> Refused
            "state" -> o.optJSONObject("playback")?.let { State(Playback.fromJson(it)) }
            "upcoming" -> Upcoming(tracks(o))
            "command" -> Action.entries.firstOrNull { it.id == o.optString("action") }
                ?.let { Command(it, if (o.isNull("value")) null else o.optDouble("value")) }
            "transfer" -> Transfer(tracks(o), o.optLong("positionMs"), o.optBoolean("playing"))
            "wrappedSync" -> WrappedSync(
                o.optInt("year"),
                o.optInt("quarter", 0),
                o.optJSONArray("entries")?.objects()?.mapNotNull(WrappedSyncItem::fromJson).orEmpty(),
            )
            "openWrapped" -> OpenWrapped(o.optInt("year"))
            else -> null
        }
    }
}

/** Entrada anual enviada desde MeisPlayer de PC para sumar a Wrapped sin duplicar. */
data class WrappedSyncItem(val track: LinkTrack, val plays: Int, val durationMs: Long) {
    fun toJson(): JSONObject = JSONObject()
        .put("track", track.toJson())
        .put("plays", plays)
        .put("durationMs", durationMs)

    companion object {
        fun fromJson(o: JSONObject): WrappedSyncItem? {
            val t = o.optJSONObject("track")?.let(LinkTrack::fromJson) ?: return null
            val plays = o.optInt("plays", 0)
            if (plays <= 0 || t.title.isBlank()) return null
            return WrappedSyncItem(t, plays, o.optLong("durationMs", 0L).coerceAtLeast(0L))
        }
    }
}
