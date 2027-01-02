package com.nessunafiore.meisplayer.sync

import com.nessunafiore.meisplayer.model.Track
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** A device with something stored; [version] changes when it writes. */
data class Slot(val device: String, val version: String)

/** The server only stores one opaque blob per device. Calls block and throw when it cannot be reached. */
interface SlotStore {
    fun devices(keys: SyncKeys): List<Slot>
    /** Null when the device has nothing any more. */
    fun get(keys: SyncKeys, device: String): String?
    fun put(keys: SyncKeys, device: String, sealed: String)
    fun delete(keys: SyncKeys, device: String)
}

/** Something played elsewhere that can be continued here. [key] names that listen. */
data class ResumeOffer(val device: String, val tracks: List<Track>, val positionMs: Long, val at: Long, val key: String)

/** A sync round without Android: same rules as sync/round.rs and sync/offer.rs on the desktop. */
object SyncRound {
    /** Songs carried to continue elsewhere. */
    const val AHEAD = 50

    /**
     * Downloads only what changed since [copies]. A device that fails does not stop the others.
     * Safe because this phone only reads where the others were; it writes none of their lists yet.
     */
    fun others(
        store: SlotStore, keys: SyncKeys, device: String, copies: MutableMap<String, Pair<String, SharedState>>,
        log: (String) -> Unit = {},
        failed: () -> Unit = {},
    ): List<SharedState> =
        store.devices(keys).filter { it.device != device }.mapNotNull { slot ->
        val held = copies[slot.device]
        // A blank version means the server did not say: never trust the copy read before.
        if (held != null && slot.version.isNotEmpty() && held.first == slot.version) return@mapNotNull held.second
        val sealed = try {
            store.get(keys, slot.device)
        } catch (error: IOException) {
            log("could not read a device: ${error.javaClass.simpleName}")
            failed()
            return@mapNotNull held?.second
        } ?: return@mapNotNull null
        val state = keys.open(slot.device, sealed)?.let { runCatching { SharedState.parse(it) }.getOrNull() }
        if (state == null) log("unreadable device copy") else copies[slot.device] = slot.version to state
        state
    }

    fun upload(store: SlotStore, keys: SyncKeys, device: String, state: SharedState) =
        store.put(keys, device, keys.seal(device, state.toJson()))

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
    fun offer(own: JSONObject?, remotes: List<SharedState>, answered: List<String>, answeredAt: Long): ResumeOffer? {
        fun key(name: String, resume: JSONObject) = "$name|${resume.firstSong()}|${resume.optLong("since")}"
        val after = maxOf(own?.optLong("at") ?: 0, answeredAt)
        // Drop what was answered before picking the latest, or it would hide the rest.
        val (name, resume) = remotes.mapNotNull { r -> r.resume?.let { r.name to it } }
            .filter { (name, resume) -> resume.optLong("at") > after && key(name, resume) !in answered }
            .maxByOrNull { it.second.optLong("at") } ?: return null
        val at = resume.optLong("at")
        val list = resume.optJSONArray("tracks") ?: return null
        val tracks = (0 until list.length()).mapNotNull { SharedTrack.toTrack(list.getJSONObject(it)) }
        return if (tracks.isEmpty()) null else ResumeOffer(name, tracks, resume.optLong("positionMs"), at, key(name, resume))
    }
}
