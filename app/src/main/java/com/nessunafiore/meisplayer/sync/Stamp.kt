package com.nessunafiore.meisplayer.sync

import org.json.JSONArray
import org.json.JSONObject
import java.util.TreeMap

/** Plain byte order, as the desktop compares text. */
internal fun byBytes(a: String, b: String): Int {
    val x = a.toByteArray()
    val y = b.toByteArray()
    for (i in 0 until minOf(x.size, y.size)) {
        val d = (x[i].toInt() and 0xff) - (y[i].toInt() and 0xff)
        if (d != 0) return d
    }
    return x.size - y.size
}

/** Who changed a value and how many times: same rules as sync/stamp.rs on the desktop. */
class Stamp(
    /** Milliseconds since 1970. Always later than the change it follows, whatever the clock says. */
    var at: Long = 0,
    /** Changes made by each device. */
    val v: TreeMap<String, Long> = TreeMap(),
    /** Who made the last one. */
    var by: String = "",
) {
    fun touch(device: String, now: Long): Stamp {
        at = maxOf(now, at + 1)
        v[device] = (v[device] ?: 0) + 1
        by = device
        return this
    }

    private fun includes(other: Stamp) = other.v.all { (device, n) -> (v[device] ?: 0) >= n }

    /** Each side has a change the other did not see. */
    fun clashes(other: Stamp) = !includes(other) && !other.includes(this)

    /** The result of joining both knows the changes of both. */
    fun absorb(other: Stamp) {
        for ((device, n) in other.v) v[device] = maxOf(v[device] ?: 0, n)
    }

    fun toJson(): JSONObject = JSONObject().put("at", at).put("v", JSONObject().also { o -> v.forEach { (k, n) -> o.put(k, n) } }).put("by", by)

    companion object {
        fun parse(o: JSONObject?): Stamp = if (o == null) Stamp() else Stamp(
            o.optLong("at"),
            TreeMap<String, Long>().apply { o.optJSONObject("v")?.let { v -> v.keys().forEach { put(it, v.getLong(it)) } } },
            o.optString("by"),
        )
    }
}

/**
 * Keeps the latest of two values: [take] is told when it is the other one. A change always has a
 * later date than the one it follows, so the order of merging does not matter.
 * Returns whether they were different and neither knew the other.
 */
internal fun settle(mine: Stamp, theirs: Stamp, order: Int, take: () -> Unit): Boolean {
    val clash = order != 0 && mine.clashes(theirs)
    val newer = compareValuesBy(theirs, mine) { it.at }.let { if (it != 0) it else if (order != 0) -order else byBytes(theirs.by, mine.by) }
    if (newer > 0) {
        take()
        mine.at = theirs.at
        mine.by = theirs.by
    }
    mine.absorb(theirs)
    return clash
}

enum class ConflictKind(val key: String) { NAME("name"), SONG("song"), SETTING("setting") }

/** [value]: a name, the value of a setting or, for a song, whether it stays. */
class Choice(val value: Any, val at: Long, val by: String) {
    constructor(value: Any, stamp: Stamp) : this(value, stamp.at, stamp.by)

    val text get() = if (value is String) JSONObject.quote(value) else value.toString()
    fun toJson(): JSONObject = JSONObject().put("value", value).put("at", at).put("by", by)
}

/** Two devices changed the same thing without having seen each other. [options]: the latest, already in use, and the other. */
class Conflict(val kind: ConflictKind, val list: String, val id: String, val options: List<Choice>) {
    val key get() = "${kind.key}|$list|$id|${options[0].at}"
    fun samePlace(other: Conflict) = kind == other.kind && list == other.list && id == other.id

    fun toJson(): JSONObject = JSONObject().put("kind", kind.key).put("list", list).put("id", id)
        .put("options", JSONArray(options.map { it.toJson() }))

    companion object {
        fun of(kind: ConflictKind, list: String, id: String, one: Choice, other: Choice): Conflict {
            val first = one.at > other.at || (one.at == other.at && byBytes(one.text, other.text) >= 0)
            return Conflict(kind, list, id, if (first) listOf(one, other) else listOf(other, one))
        }

        fun parse(o: JSONObject): Conflict? {
            val kind = ConflictKind.entries.firstOrNull { it.key == o.optString("kind") } ?: return null
            val options = o.optJSONArray("options")?.takeIf { it.length() == 2 } ?: return null
            return Conflict(kind, o.optString("list"), o.optString("id"), List(2) {
                val c = options.getJSONObject(it)
                Choice(c.get("value"), c.optLong("at"), c.optString("by"))
            })
        }
    }
}
