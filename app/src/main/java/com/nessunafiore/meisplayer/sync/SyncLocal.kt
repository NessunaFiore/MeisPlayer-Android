package com.nessunafiore.meisplayer.sync

import com.nessunafiore.meisplayer.model.Track
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.TreeMap

/** A list of this phone with its songs. */
data class PhoneList(val id: Long, val name: String, val favorites: Boolean, val source: String?, val tracks: List<Track>)

/** What of this phone is synced. Calls block. */
interface SyncData {
    /** The lists and which songs they have, without reading every song. */
    fun outline(): String
    /** Nobody else writes meanwhile, and it is all done or nothing. */
    fun <T> atomically(block: () -> T): T
    fun lists(): List<PhoneList>
    fun createList(name: String, source: String?): Long
    fun renameList(id: Long, name: String)
    fun deleteList(id: Long)
    fun setTracks(id: Long, tracks: List<Track>)
    /** Seconds since 1970 and song; null if the user does not keep a history. */
    fun plays(): List<Pair<Long, Track>>?
    fun addPlays(plays: List<Pair<Long, Track>>)
    fun clearPlays(until: Long)
    /** Synced settings as they are now. */
    fun settings(): Map<String, Any>
    /** What the app starts with is not something the user chose. */
    fun isDefault(key: String, value: Any): Boolean
    /** Whether it changed something: not for a value this version does not know. */
    fun applySetting(key: String, value: Any): Boolean
    /** Online song a file of this phone was downloaded from. */
    fun videoOf(file: String): String?
    /** What was written is now visible to the rest of the app. */
    fun written()
}

/** The other devices, as last read. */
class Peer(val rev: Long, val name: String, val resume: JSONObject?) {
    fun toJson(): JSONObject = JSONObject().put("rev", rev).put("name", name).put("resume", resume ?: JSONObject.NULL)
}

/** What was agreed last time, kept only on this phone. */
class SyncLocal(
    var shared: SharedState = SharedState(),
    /** Which list of this phone is each shared one. */
    val ids: TreeMap<String, Long> = TreeMap(),
    /** Each setting as it was here at the last round. */
    val seen: MutableMap<String, Any> = TreeMap(),
    /** Online song each file of this phone was matched with. */
    val stands: TreeMap<String, String> = TreeMap(),
    val peers: TreeMap<String, Peer> = TreeMap(),
    /** Fingerprint of the last copy the server took from this phone. */
    var sent: String = "",
    var conflicts: List<Conflict> = emptyList(),
    /** The last "continue here" offers the user answered, and the newest of them. */
    var answered: List<String> = emptyList(),
    var answeredAt: Long = 0,
    /** Day (UTC) and requests made in it. */
    var day: Long = 0,
    var spent: Int = 0,
    /** The server asked to be left alone until then. */
    var rest: Long = 0,
    /** In a group now. After leaving, what was agreed is kept in case it comes back. */
    var active: Boolean = false,
    /** Removed from the group by another device, and the user has not read it yet. */
    var moved: Boolean = false,
    /** When the last sync was and how the lists were then. */
    var last: Long = 0,
    var lists: String = "",
) {
    /**
     * Out of the group. Coming back to the same one goes on from here, so that what was removed
     * meanwhile is not taken for something new.
     */
    fun setAside() {
        active = false
        sent = ""
        peers.clear()
        conflicts = emptyList()
    }

    /** A new group: a plain union with whoever joins. The day's allowance is still the same. */
    fun startOver() {
        setAside()
        shared = SharedState()
        ids.clear()
        seen.clear()
        stands.clear()
        answered = emptyList()
        answeredAt = 0
    }

    /** The user cleared the history of this phone: the others clear theirs. */
    fun forgetHistory(now: Long) {
        shared.clearedAt = maxOf(shared.clearedAt, now / 1000)
        shared.plays.clear()
        shared.skips.clear()
    }

    fun toJson(): String = JSONObject()
        .put("shared", JSONObject(shared.toJson()))
        .put("ids", JSONObject().also { o -> ids.forEach { (k, v) -> o.put(k, v) } })
        .put("seen", JSONObject().also { o -> seen.forEach { (k, v) -> o.put(k, v) } })
        .put("stands", JSONObject().also { o -> stands.forEach { (k, v) -> o.put(k, v) } })
        .put("peers", JSONObject().also { o -> peers.forEach { (k, v) -> o.put(k, v.toJson()) } })
        .put("sent", sent).put("conflicts", JSONArray(conflicts.map { it.toJson() }))
        .put("answered", JSONArray(answered)).put("answeredAt", answeredAt)
        .put("day", day).put("spent", spent).put("rest", rest)
        .put("active", active).put("moved", moved).put("last", last).put("lists", lists)
        .toString()

    companion object {
        fun parse(text: String?): SyncLocal {
            val o = text?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return SyncLocal()
            return SyncLocal(
                o.optJSONObject("shared")?.let { SharedState.parse(it.toString()) } ?: SharedState(),
                TreeMap<String, Long>().apply { o.optJSONObject("ids")?.let { i -> i.keys().forEach { put(it, i.getLong(it)) } } },
                TreeMap<String, Any>().apply { o.optJSONObject("seen")?.let { i -> i.keys().forEach { put(it, i.get(it)) } } },
                o.texts("stands"),
                TreeMap<String, Peer>().apply {
                    o.objects("peers").forEach { (k, v) -> put(k, Peer(v.optLong("rev"), v.optString("name"), v.optJSONObject("resume"))) }
                },
                o.optString("sent"),
                o.optJSONArray("conflicts")?.let { a -> List(a.length()) { Conflict.parse(a.getJSONObject(it)) }.filterNotNull() }.orEmpty(),
                o.optJSONArray("answered")?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty(),
                o.optLong("answeredAt"), o.optLong("day"), o.optInt("spent"),
                o.optLong("rest"), o.optBoolean("active"), o.optBoolean("moved"), o.optLong("last"), o.optString("lists"),
            )
        }

        fun hash(text: String, bytes: Int = 16): String =
            MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).take(bytes).joinToString("") { "%02x".format(it) }
    }
}
