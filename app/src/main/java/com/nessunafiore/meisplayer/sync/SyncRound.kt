package com.nessunafiore.meisplayer.sync

import com.nessunafiore.meisplayer.model.Track
import org.json.JSONArray
import org.json.JSONObject

/** Something played elsewhere that can be continued here. [key] names that listen. */
data class ResumeOffer(val device: String, val tracks: List<Track>, val positionMs: Long, val at: Long, val key: String)

/** Where each device left off: same rules as sync/capture.rs and sync/offer.rs on the desktop. */
object SyncRound {
    /** Songs carried to continue elsewhere. */
    const val AHEAD = 50

    /** This device's place. An idle player must not look like the latest one: the date moves only when it moved. */
    fun resume(previous: JSONObject?, now: Pair<List<Track>, Long>?, playing: Boolean, at: Long): JSONObject? {
        if (now == null || (previous == null && !playing)) return previous
        // The position belongs to the current song: if that one cannot travel, nothing changes.
        if (now.first.firstOrNull()?.let(SharedTrack::from) == null) return previous
        val tracks = now.first.mapNotNull(SharedTrack::from).take(AHEAD)
        val sameSong = previous?.takeIf { it.firstSong() == tracks.first().getString("id") }
        if (sameSong != null && sameSong.optLong("positionMs") == now.second) return sameSong
        return JSONObject().put("tracks", JSONArray(tracks)).put("positionMs", now.second).put("at", at)
            .put("since", sameSong?.optLong("since") ?: at)
    }

    private fun JSONObject.firstSong() = optJSONArray("tracks")?.optJSONObject(0)?.optString("id").orEmpty()

    /** The latest thing played elsewhere, if newer than here and than what was already answered. */
    fun offer(own: JSONObject?, peers: Collection<Peer>, answered: List<String>, answeredAt: Long): ResumeOffer? {
        fun key(name: String, resume: JSONObject) = "$name|${resume.firstSong()}|${resume.optLong("since")}"
        val after = maxOf(own?.optLong("at") ?: 0, answeredAt)
        // Drop what was answered before picking the latest, or it would hide the rest.
        val (name, resume) = peers.mapNotNull { r -> r.resume?.let { r.name to it } }
            .filter { (name, resume) -> resume.optLong("at") > after && key(name, resume) !in answered }
            .maxByOrNull { it.second.optLong("at") } ?: return null
        val at = resume.optLong("at")
        val list = resume.optJSONArray("tracks") ?: return null
        val tracks = (0 until list.length()).mapNotNull { SharedTrack.toTrack(list.getJSONObject(it)) }
        return if (tracks.isEmpty()) null else ResumeOffer(name, tracks, resume.optLong("positionMs"), at, key(name, resume))
    }
}
