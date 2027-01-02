package com.nessunafiore.meisplayer.sync

import org.json.JSONArray
import org.json.JSONObject
import java.util.TreeMap

private fun JSONObject.objects(key: String): List<Pair<String, JSONObject>> =
    optJSONObject(key)?.let { o -> o.keys().asSequence().map { it to o.getJSONObject(it) }.toList() }.orEmpty()

private fun byBytes(a: String, b: String): Int {
    val x = a.toByteArray()
    val y = b.toByteArray()
    for (i in 0 until minOf(x.size, y.size)) {
        val d = (x[i].toInt() and 0xff) - (y[i].toInt() and 0xff)
        if (d != 0) return d
    }
    return x.size - y.size
}

private fun byElements(a: List<String>, b: List<String>): Int {
    for (i in 0 until minOf(a.size, b.size)) byBytes(a[i], b[i]).let { if (it != 0) return it }
    return a.size - b.size
}

/** A synced list. Items are kept as the desktop wrote them: {at, removed, track}. */
class SharedList(
    var name: String = "",
    var namedAt: Long = 0,
    /** A list never comes back: its id is not reused. */
    var deleted: Boolean = false,
    val items: TreeMap<String, JSONObject> = TreeMap(),
    var order: List<String> = emptyList(),
    var orderedAt: Long = 0,
) {
    /** Ids of the songs still there, in the agreed order; newcomers go last. */
    fun live(): List<String> {
        fun alive(id: String) = items[id]?.takeIf { !it.optBoolean("removed") && it.optJSONObject("track") != null }
        val ordered = order.filter { alive(it) != null }
        val rest = items.keys.filter { alive(it) != null && it !in order }.sortedBy { items.getValue(it).optLong("at") }
        return ordered + rest
    }

    fun merge(other: SharedList) {
        deleted = deleted || other.deleted
        if (other.namedAt > namedAt || (other.namedAt == namedAt && byBytes(other.name, name) > 0)) {
            name = other.name
            namedAt = other.namedAt
        }
        if (other.orderedAt > orderedAt || (other.orderedAt == orderedAt && byElements(other.order, order) > 0)) {
            order = other.order
            orderedAt = other.orderedAt
        }
        for ((id, theirs) in other.items) {
            val mine = items[id]
            val newer = mine == null || theirs.optLong("at") > mine.optLong("at") ||
                (theirs.optLong("at") == mine.optLong("at") && theirs.optBoolean("removed") && !mine.optBoolean("removed"))
            if (newer) items[id] = JSONObject(theirs.toString())
        }
    }

    fun toJson(): JSONObject = JSONObject()
        .put("name", name).put("namedAt", namedAt).put("deleted", deleted)
        .put("items", JSONObject().also { o -> items.forEach { (k, v) -> o.put(k, v) } })
        .put("order", JSONArray(order)).put("orderedAt", orderedAt)

    companion object {
        fun parse(o: JSONObject) = SharedList(
            o.optString("name"), o.optLong("namedAt"), o.optBoolean("deleted"),
            TreeMap<String, JSONObject>().apply { putAll(o.objects("items")) },
            o.optJSONArray("order")?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty(),
            o.optLong("orderedAt"),
        )
    }
}

/** What one device uploads; same shape and same merge rules as sync/state.rs on the desktop. */
class SharedState(
    /** Name of the device that wrote this copy. */
    var name: String = "",
    /** {tracks, positionMs, at}. Only the writer's own; never merged. */
    var resume: JSONObject? = null,
    val lists: TreeMap<String, SharedList> = TreeMap(),
    /** {at (seconds), track}, keyed by time and track, so the oldest come first. */
    val plays: TreeMap<String, JSONObject> = TreeMap(),
    val skips: TreeMap<String, JSONObject> = TreeMap(),
    var clearedAt: Long = 0,
    /** {at, value} by setting name. */
    val settings: TreeMap<String, JSONObject> = TreeMap(),
) {
    fun addPlay(at: Long, track: JSONObject) = add(plays, at, track)
    fun addSkip(at: Long, track: JSONObject) = add(skips, at, track)

    private fun add(to: TreeMap<String, JSONObject>, at: Long, track: JSONObject) {
        to["%013d:%s".format(java.util.Locale.ROOT, at, track.getString("id"))] = JSONObject().put("at", at).put("track", track)
    }

    /** Drops what was cleared and the oldest over the limits. */
    fun trim() {
        for ((map, keep) in listOf(plays to PLAYS, skips to SKIPS)) {
            map.values.removeAll { it.optLong("at") <= clearedAt }
            while (map.size > keep) map.pollFirstEntry()
        }
    }

    fun merge(other: SharedState) {
        for ((id, theirs) in other.lists) lists.getOrPut(id) { SharedList() }.merge(theirs)
        clearedAt = maxOf(clearedAt, other.clearedAt)
        plays.putAll(other.plays)
        skips.putAll(other.skips)
        trim()
        for ((key, theirs) in other.settings) {
            val mine = settings[key]
            val newer = mine == null || theirs.optLong("at") > mine.optLong("at") ||
                (theirs.optLong("at") == mine.optLong("at") && byBytes(text(theirs), text(mine)) > 0)
            if (newer) settings[key] = JSONObject(theirs.toString())
        }
    }

    /** The value as the desktop compares it: its JSON text. */
    private fun text(setting: JSONObject): String =
        setting.opt("value").let { if (it is String) "\"$it\"" else it.toString() }

    fun toJson(): String {
        fun map(m: Map<String, JSONObject>) = JSONObject().also { o -> m.forEach { (k, v) -> o.put(k, v) } }
        return JSONObject()
            .put("name", name).put("resume", resume ?: JSONObject.NULL)
            .put("lists", JSONObject().also { o -> lists.forEach { (k, v) -> o.put(k, v.toJson()) } })
            .put("plays", map(plays)).put("skips", map(skips))
            .put("clearedAt", clearedAt).put("settings", map(settings))
            .toString()
    }

    companion object {
        const val PLAYS = 2000
        const val SKIPS = 500

        fun parse(text: String): SharedState {
            val o = JSONObject(text)
            fun map(key: String) = TreeMap<String, JSONObject>().apply { putAll(o.objects(key)) }
            return SharedState(
                o.optString("name"), o.optJSONObject("resume"),
                TreeMap<String, SharedList>().apply { o.objects("lists").forEach { (k, v) -> put(k, SharedList.parse(v)) } },
                map("plays"), map("skips"), o.optLong("clearedAt"), map("settings"),
            )
        }
    }
}
