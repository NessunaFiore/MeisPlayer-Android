package com.nessunafiore.meisplayer.online

import com.nessunafiore.meisplayer.core.util.objects
import com.nessunafiore.meisplayer.link.LinkTrack
import org.json.JSONArray
import org.json.JSONObject

/** Mensajes con el servidor de salas. La app de PC usa los mismos (online/protocol.rs). */
data class Member(val id: String, val name: String, val photo: String?, val seeds: List<String> = emptyList()) {
    companion object {
        fun fromJson(o: JSONObject): Member {
            val rawSeeds = o.optJSONArray("seeds")
            val seeds = if (rawSeeds == null) emptyList() else List(rawSeeds.length()) { rawSeeds.optString(it) }.filter { it.length == 11 }
            return Member(o.optString("id"), o.optString("name"), if (o.isNull("photo")) null else o.optString("photo"), seeds)
        }
    }
}

data class RoomItem(val id: String, val track: LinkTrack, val by: Member)

data class RoomState(
    /** Suena en todos a la vez; si no, solo en [player]. */
    val everywhere: Boolean, val player: String?, val queue: List<RoomItem>, val current: String?, val playing: Boolean,
    /** Minuto en el instante [at] del servidor. */
    val positionMs: Long, val at: Long, val now: Long, val members: List<Member>,
) {
    companion object {
        fun fromJson(o: JSONObject) = RoomState(
            o.optString("mode") != "one", o.optString("player"),
            o.optJSONArray("queue")?.objects().orEmpty().map { RoomItem(it.getString("id"), LinkTrack.fromJson(it.getJSONObject("track")), Member.fromJson(it.getJSONObject("by"))) },
            if (o.isNull("current")) null else o.optString("current"), o.optBoolean("playing"),
            o.optLong("positionMs"), o.optLong("at"), o.optLong("now"), o.optJSONArray("members")?.objects().orEmpty().map(Member::fromJson),
        )
    }
}

/** Lo que alguien pide. `from` es la canción que veía al pedirlo. */
sealed class Ask(private val type: String, private vararg val fields: Pair<String, Any?>) {
    /** Suena a continuación; con [end], al final. */
    class Add(track: LinkTrack, end: Boolean = false) : Ask("add", "track" to track.toJson(), "end" to end)
    /** Varias seguidas, a continuación; con [end], al final de la cola. */
    class AddMany(tracks: List<LinkTrack>, end: Boolean = false) : Ask("addMany", "tracks" to JSONArray(tracks.map { it.toJson() }), "end" to end)
    class Remove(id: String) : Ask("remove", "id" to id)
    class Move(id: String, before: String?) : Ask("move", "id" to id, "before" to before)
    class Next(from: String) : Ask("next", "from" to from)
    class Previous(from: String) : Ask("previous", "from" to from)
    class Jump(id: String) : Ask("jump", "id" to id)
    class Play : Ask("play")
    class Pause(positionMs: Long?) : Ask("pause", "positionMs" to positionMs)
    class Seek(positionMs: Long) : Ask("seek", "positionMs" to positionMs)
    class Mode(everywhere: Boolean, player: String?) : Ask("mode", "mode" to if (everywhere) "all" else "one", "player" to player)
    class Close : Ask("close")

    fun toJson(): JSONObject = JSONObject().put("t", type).also { o -> for ((key, value) in fields) o.put(key, value ?: JSONObject.NULL) }

    companion object {
        /** Bytes de canciones por mensaje, con margen sobre los 4096 que admite el servidor. */
        private const val GROUP = 3_600

        /** Las canciones agregadas de una vez, en los mensajes que hagan falta. */
        fun addAll(tracks: List<LinkTrack>, end: Boolean = false): List<Ask> {
            if (tracks.size < 2) return tracks.map { Add(it, end) }
            val groups = ArrayList<MutableList<LinkTrack>>()
            var size = GROUP
            for (track in tracks) {
                val length = track.toJson().toString().toByteArray().size + 1
                if (size + length > GROUP) { groups += ArrayList<LinkTrack>(); size = 0 }
                size += length
                groups.last() += track
            }
            return groups.map { AddMany(it, end) }
        }
    }
}
