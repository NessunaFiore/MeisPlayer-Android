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

    /** Para mostrarla aquí. Un archivo del otro equipo no tiene nada que abrir en este. */
    fun shown(): Track {
        val stream = videoId ?: audiusId?.let { Track.AUDIUS_PREFIX + it }
        val id = videoId?.let(Track::streamId) ?: audiusId?.let { "audius:$it" } ?: "$AWAY$title|$artist"
        return Track(id, title, artist, album.orEmpty(), durationMs, videoId = stream, coverUrl = coverUrl)
    }

    fun toJson(): JSONObject = JSONObject().put("title", title).put("artists", JSONArray(artists)).put("album", album ?: JSONObject.NULL)
        .put("durationMs", if (durationMs > 0) durationMs else JSONObject.NULL)
        .put("coverUrl", coverUrl ?: JSONObject.NULL).put("videoId", videoId ?: JSONObject.NULL).put("audiusId", audiusId ?: JSONObject.NULL)

    companion object {
        /** Comienzo del identificador de una canción que solo existe en el otro equipo. */
        const val AWAY = "away:"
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
    val shuffle: Boolean = false, val repeat: String = "off",
    /** Dirección de la party abierta en ese dispositivo. */
    val party: String? = null,
    /** Cuánto lleva callado; así se sabe cuál de los dos sonó el último. */
    val idleMs: Long? = null,
) {
    val sounds get() = playing || loading

    fun toJson(): JSONObject = JSONObject().put("track", track?.toJson() ?: JSONObject.NULL).put("playing", playing).put("loading", loading)
        .put("positionMs", positionMs).put("durationMs", if (durationMs > 0) durationMs else JSONObject.NULL).put("volume", volume.toDouble())
        .put("shuffle", shuffle).put("repeat", repeat).put("party", party ?: JSONObject.NULL)
        .apply { idleMs?.let { put("idleMs", it) } }

    companion object {
        fun fromJson(o: JSONObject) = Playback(
            o.optJSONObject("track")?.let(LinkTrack::fromJson), o.optBoolean("playing"), o.optBoolean("loading"),
            o.optLong("positionMs", 0), o.optLong("durationMs", 0), o.optDouble("volume", 0.0).toFloat(),
            o.optBoolean("shuffle", false), o.optString("repeat", "off").ifEmpty { "off" },
            o.text("party")?.takeIf { it.startsWith("http://") },
            if (o.isNull("idleMs")) null else o.optLong("idleMs").coerceAtLeast(0),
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
    /** Quita la canción en esa posición dentro de las siguientes. */
    REMOVE("remove"),
    /** Alterna aleatorio. */
    SHUFFLE("shuffle"),
    /** Cambia el modo de repetición. */
    REPEAT("repeat"),
}

/** Una lista del teléfono, sin sus canciones. La huella cambia con cualquier cambio. */
data class ListInfo(val id: Long, val name: String, val favorites: Boolean, val source: String?, val digest: String) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("favorites", favorites).put("source", source ?: JSONObject.NULL).put("digest", digest)
}

sealed interface Message {
    data object Ping : Message
    data object Pull : Message
    data object Refused : Message
    data class State(val playback: Playback) : Message
    data class Upcoming(val tracks: List<LinkTrack>) : Message
    data class Command(val action: Action, val value: Double? = null) : Message
    data class Transfer(val tracks: List<LinkTrack>, val positionMs: Long, val playing: Boolean) : Message
    /** Que suenen a continuación. */
    data class Enqueue(val tracks: List<LinkTrack>) : Message
    data class WrappedSync(val year: Int, val quarter: Int = 0, val entries: List<WrappedSyncItem>) : Message
    data class OpenWrapped(val year: Int) : Message
    /** La clave del buzón de la PC, para igualarse también cuando esté apagada. */
    data class Mailbox(val key: String) : Message
    /** Las listas de este teléfono. [first]: acaba de conectarse. */
    data class ListIndex(val first: Boolean, val lists: List<ListInfo>) : Message
    data class ListWant(val ids: List<Long>) : Message
    data class ListTracks(val id: Long, val digest: String, val last: Boolean, val tracks: List<LinkTrack>, val keys: List<String>) : Message
    /** Cambios para una lista; con [id] 0, es una nueva. En [order], "+0" es la primera añadida. */
    data class ListPatch(
        val token: Long, val id: Long, val name: String, val source: String?, val drop: List<String>, val add: List<LinkTrack>,
        val order: List<String>, val last: Boolean,
    ) : Message
    /** [keys]: nula si la canción no se encontró y vacía si hay que reintentar. */
    data class ListApplied(val token: Long, val id: Long, val before: String, val digest: String, val keys: List<String?>) : Message
    data class ListDrop(val id: Long) : Message

    fun toJson(): JSONObject = when (this) {
        Ping -> type("ping")
        Pull -> type("pull")
        Refused -> type("refused")
        is State -> type("state").put("playback", playback.toJson())
        is Upcoming -> type("upcoming").put("tracks", list(tracks))
        is Command -> type("command").put("action", action.id).put("value", value ?: JSONObject.NULL)
        is Transfer -> type("transfer").put("tracks", list(tracks)).put("positionMs", positionMs).put("playing", playing)
        is Enqueue -> type("enqueue").put("tracks", list(tracks))
        is WrappedSync -> type("wrappedSync").put("year", year).put("quarter", quarter).put("entries", JSONArray(entries.map { it.toJson() }))
        is OpenWrapped -> type("openWrapped").put("year", year)
        is Mailbox -> type("mailbox").put("key", key)
        is ListIndex -> type("listIndex").put("first", first).put("lists", JSONArray(lists.map { it.toJson() }))
        is ListWant -> type("listWant").put("ids", JSONArray(ids))
        is ListTracks -> type("listTracks").put("id", id).put("digest", digest).put("last", last).put("tracks", list(tracks)).put("keys", JSONArray(keys))
        is ListPatch -> type("listPatch").put("token", token).put("id", id).put("name", name).put("source", source ?: JSONObject.NULL)
            .put("drop", JSONArray(drop)).put("add", list(add)).put("order", JSONArray(order)).put("last", last)
        is ListApplied -> type("listApplied").put("token", token).put("id", id).put("before", before).put("digest", digest)
            .put("keys", JSONArray(keys.map { it ?: JSONObject.NULL }))
        is ListDrop -> type("listDrop").put("id", id)
    }

    companion object {
        private fun type(name: String) = JSONObject().put("type", name)
        private fun list(tracks: List<LinkTrack>) = JSONArray(tracks.map { it.toJson() })
        private fun tracks(o: JSONObject, key: String = "tracks") = o.optJSONArray(key)?.objects()?.map(LinkTrack::fromJson).orEmpty()
        private fun texts(o: JSONObject, key: String) = o.optJSONArray(key)?.let { a -> List(a.length()) { a.optString(it) } }.orEmpty()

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
            "enqueue" -> Enqueue(tracks(o))
            "wrappedSync" -> WrappedSync(
                o.optInt("year"),
                o.optInt("quarter", 0),
                o.optJSONArray("entries")?.objects()?.mapNotNull(WrappedSyncItem::fromJson).orEmpty(),
            )
            "openWrapped" -> OpenWrapped(o.optInt("year"))
            "mailbox" -> Mailbox(o.optString("key"))
            "listWant" -> ListWant(o.optJSONArray("ids")?.let { a -> List(a.length()) { a.optLong(it) } }.orEmpty())
            "listPatch" -> ListPatch(
                o.optLong("token"), o.optLong("id"), o.optString("name"), o.text("source"), texts(o, "drop"), tracks(o, "add"), texts(o, "order"), o.optBoolean("last"),
            )
            "listDrop" -> ListDrop(o.optLong("id"))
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
