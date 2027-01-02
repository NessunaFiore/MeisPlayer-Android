package com.nessunafiore.meisplayer.sync

import org.json.JSONArray
import org.json.JSONObject
import java.util.TreeMap
import java.util.TreeSet

internal fun JSONObject.objects(key: String): List<Pair<String, JSONObject>> =
    optJSONObject(key)?.let { o -> o.keys().asSequence().map { it to o.getJSONObject(it) }.toList() }.orEmpty()

internal fun JSONObject.texts(key: String): TreeMap<String, String> = TreeMap<String, String>().apply {
    optJSONObject(key)?.let { o -> o.keys().forEach { put(it, o.getString(it)) } }
}

private fun JSONObject.text(key: String): String? = if (isNull(key)) null else getString(key)

private fun JSONObject.list(key: String): List<String> = optJSONArray(key)?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty()

private fun byElements(a: List<String>, b: List<String>): Int {
    for (i in 0 until minOf(a.size, b.size)) byBytes(a[i], b[i]).let { if (it != 0) return it }
    return a.size - b.size
}

/** A song of a list, there or removed. [track] is kept as the desktop wrote it. */
class SharedItem(val stamp: Stamp, var removed: Boolean, var track: JSONObject?) {
    fun toJson(): JSONObject = JSONObject().put("stamp", stamp.toJson()).put("removed", removed).put("track", track ?: JSONObject.NULL)

    companion object {
        fun parse(o: JSONObject) = SharedItem(Stamp.parse(o.optJSONObject("stamp")), o.optBoolean("removed"), o.optJSONObject("track"))
    }
}

class SharedSetting(val stamp: Stamp, var value: Any) {
    /** The value as the desktop compares it: its JSON text. */
    val text get() = value.let { if (it is String) JSONObject.quote(it) else it.toString() }
    fun toJson(): JSONObject = JSONObject().put("stamp", stamp.toJson()).put("value", value)
}

class SharedList(
    var name: String = "",
    named: Stamp = Stamp(),
    /** Every id it goes by was deleted. An id is not reused. */
    var deleted: Boolean = false,
    val items: TreeMap<String, SharedItem> = TreeMap(),
    var order: List<String> = emptyList(),
    var orderedAt: Long = 0,
    /** Where it was imported from. */
    var source: String? = null,
    /** Turned out to be the same list as this other one, which has everything now. */
    var into: String? = null,
    /** The ids it goes by that someone deleted: a deletion only reaches what that device knew. */
    val ends: TreeSet<String> = TreeSet(),
) {
    var named: Stamp = named
        private set

    /** Nothing else is kept of it, so every device ends up with the same. */
    fun clear() {
        name = ""
        named = Stamp()
        deleted = true
        items.clear()
        order = emptyList()
        orderedAt = 0
        source = null
    }

    /** Ids of the songs still there, in the agreed order; newcomers go last. */
    fun live(): List<String> {
        fun alive(id: String) = items[id]?.let { !it.removed && it.track != null } == true
        val known = order.toHashSet()
        val rest = items.keys.filter { it !in known && alive(it) }.sortedBy { items.getValue(it).stamp.at }
        return order.filter(::alive) + rest
    }

    fun merge(uid: String, other: SharedList): List<Conflict> {
        val found = mutableListOf<Conflict>()
        ends += other.ends
        source = listOfNotNull(source, other.source).minOrNull()
        val was = Choice(name, named)
        val theirName = Choice(other.name, other.named)
        if (settle(named, other.named, byBytes(name, other.name)) { name = other.name }) {
            found += Conflict.of(ConflictKind.NAME, uid, "", was, theirName)
        }
        if (other.orderedAt > orderedAt || (other.orderedAt == orderedAt && byElements(other.order, order) > 0)) {
            order = other.order
            orderedAt = other.orderedAt
        }
        for ((id, theirs) in other.items) {
            val mine = items[id]
            if (mine == null) {
                items[id] = SharedItem.parse(JSONObject(theirs.toJson().toString()))
                continue
            }
            val before = Choice(!mine.removed, mine.stamp)
            val after = theirs.stamp.at > mine.stamp.at || (theirs.stamp.at == mine.stamp.at && byBytes(theirs.stamp.by, mine.stamp.by) > 0)
            if (after && theirs.track != null) mine.track = theirs.track
            if (settle(mine.stamp, theirs.stamp, mine.removed.compareTo(theirs.removed)) { mine.removed = theirs.removed }) {
                found += Conflict.of(ConflictKind.SONG, uid, id, before, Choice(!theirs.removed, theirs.stamp))
            }
        }
        return found
    }

    fun toJson(): JSONObject = JSONObject()
        .put("name", name).put("named", named.toJson()).put("deleted", deleted)
        .put("items", JSONObject().also { o -> items.forEach { (k, v) -> o.put(k, v.toJson()) } })
        .put("order", JSONArray(order)).put("orderedAt", orderedAt)
        // put leaves out what is null.
        .put("source", source).put("into", into)
        .put("ends", if (ends.isEmpty()) null else JSONArray(ends))

    companion object {
        fun parse(o: JSONObject) = SharedList(
            o.optString("name"), Stamp.parse(o.optJSONObject("named")), o.optBoolean("deleted"),
            TreeMap<String, SharedItem>().apply { o.objects("items").forEach { (k, v) -> put(k, SharedItem.parse(v)) } },
            o.list("order"),
            o.optLong("orderedAt"), o.text("source"), o.text("into"), TreeSet(o.list("ends")),
        )
    }
}

/** What one device uploads; same shape and same merge rules as sync/state.rs on the desktop. */
class SharedState(
    /** Name of the device that wrote this copy. */
    var name: String = "",
    /** {tracks, positionMs, at, since}. Only the writer's own; never merged. */
    var resume: JSONObject? = null,
    /** How each device calls itself, by its id in the stamps. */
    val devices: TreeMap<String, String> = TreeMap(),
    val lists: TreeMap<String, SharedList> = TreeMap(),
    /** {at (seconds), track}, keyed by time and track, so the oldest come first. */
    val plays: TreeMap<String, JSONObject> = TreeMap(),
    val skips: TreeMap<String, JSONObject> = TreeMap(),
    var clearedAt: Long = 0,
    val settings: TreeMap<String, SharedSetting> = TreeMap(),
    /** The group changed its key: the new one, sealed for each linked phone. */
    val moved: TreeMap<String, String> = TreeMap(),
    /** Tells this group from any other, even after its key changes. */
    var family: String = "",
) {
    fun addPlay(at: Long, track: JSONObject) {
        plays["%013d:%s".format(java.util.Locale.ROOT, at, track.getString("id"))] = JSONObject().put("at", at).put("track", track)
    }

    /** Drops what was cleared and the oldest over the limits. */
    fun trim() {
        for ((map, keep) in listOf(plays to PLAYS, skips to SKIPS)) {
            map.values.removeAll { it.optLong("at") <= clearedAt }
            while (map.size > keep) map.pollFirstEntry()
        }
    }

    /** Adds what the other copy has. What both changed without seeing each other is returned. */
    fun merge(other: SharedState): List<Conflict> {
        val found = mutableListOf<Conflict>()
        found += mergeLists(other)
        if (family.isEmpty() || (other.family.isNotEmpty() && other.family < family)) family = other.family
        for ((id, theirs) in other.devices) if (byBytes(theirs, devices[id].orEmpty()) > 0) devices[id] = theirs
        clearedAt = maxOf(clearedAt, other.clearedAt)
        plays.putAll(other.plays)
        skips.putAll(other.skips)
        trim()
        for ((key, theirs) in other.settings) {
            val mine = settings[key]
            if (mine == null) {
                settings[key] = SharedSetting(Stamp.parse(theirs.stamp.toJson()), theirs.value)
                continue
            }
            val before = Choice(mine.value, mine.stamp)
            if (settle(mine.stamp, theirs.stamp, byBytes(mine.text, theirs.text)) { mine.value = theirs.value }) {
                found += Conflict.of(ConflictKind.SETTING, "", key, before, Choice(theirs.value, theirs.stamp))
            }
        }
        return found
    }

    /** The stamp of what a clash is about. */
    fun stampOf(c: Conflict): Stamp? = when (c.kind) {
        ConflictKind.NAME -> lists[c.list]?.takeUnless { it.deleted }?.named
        ConflictKind.SONG -> lists[c.list]?.takeUnless { it.deleted }?.items?.get(c.id)?.stamp
        ConflictKind.SETTING -> settings[c.id]?.stamp
    }

    /** Puts the chosen value as a change made now. */
    fun set(c: Conflict, value: Any, by: String, at: Long) {
        when (c.kind) {
            ConflictKind.NAME -> lists[c.list]?.name = value.toString()
            ConflictKind.SONG -> lists[c.list]?.items?.get(c.id)?.removed = value == false
            ConflictKind.SETTING -> settings[c.id]?.value = value
        }
        stampOf(c)?.touch(by, at)
    }

    fun toJson(): String {
        fun map(m: Map<String, Any>) = JSONObject().also { o -> m.forEach { (k, v) -> o.put(k, v) } }
        return JSONObject()
            .put("name", name).put("devices", map(devices)).put("resume", resume ?: JSONObject.NULL)
            .put("lists", map(lists.mapValues { it.value.toJson() }))
            .put("plays", map(plays)).put("skips", map(skips))
            .put("family", family).put("clearedAt", clearedAt).put("settings", map(settings.mapValues { it.value.toJson() }))
            .apply { if (moved.isNotEmpty()) put("moved", map(moved)) }
            .toString()
    }

    companion object {
        const val PLAYS = 2000
        const val SKIPS = 500

        fun parse(text: String): SharedState {
            val o = JSONObject(text)
            fun map(key: String) = TreeMap<String, JSONObject>().apply { putAll(o.objects(key)) }
            return SharedState(
                o.optString("name"), o.optJSONObject("resume"), o.texts("devices"),
                TreeMap<String, SharedList>().apply { o.objects("lists").forEach { (k, v) -> put(k, SharedList.parse(v)) } },
                map("plays"), map("skips"), o.optLong("clearedAt"),
                TreeMap<String, SharedSetting>().apply {
                    o.objects("settings").forEach { (k, v) -> put(k, SharedSetting(Stamp.parse(v.optJSONObject("stamp")), v.get("value"))) }
                },
                o.texts("moved"), o.optString("family"),
            )
        }
    }
}
