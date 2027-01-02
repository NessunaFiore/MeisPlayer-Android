package com.nessunafiore.meisplayer.sync

import org.json.JSONObject

/*
 * Which list is which. Each one gets its own id where it is made; when two devices turn out to have
 * the same list, by where it came from or by its name, one id takes over the other.
 * Same rules as sync/lists.rs on the desktop.
 */

private fun same(a: SharedList, b: SharedList): Boolean =
    if (a.source != null && b.source != null) a.source == b.source
    else a.name.trim().lowercase() == b.name.trim().lowercase()

/** The id that has the songs of [uid] now. */
fun SharedState.resolve(uid: String): String {
    var at = uid
    // Always towards a smaller id, so it ends.
    while (true) at = lists[at]?.into?.takeIf { it < at } ?: return at
}

/** Two ids for one list: the smaller one stays, on every device. */
fun SharedState.unite(one: String, other: String) {
    val a = resolve(one)
    val b = resolve(other)
    if (a == b) return
    val keep = minOf(a, b)
    val gone = maxOf(a, b)
    val moved = lists.remove(gone) ?: SharedList()
    val list = lists.getOrPut(keep) { SharedList() }
    // Deleting the half one device had does not take the other one with it.
    if (!moved.deleted) list.merge(keep, moved)
    lists[gone] = SharedList(into = keep)
}

internal fun SharedState.mergeLists(other: SharedState): List<Conflict> {
    val found = mutableListOf<Conflict>()
    for ((uid, theirs) in other.lists) {
        if (theirs.into != null) continue
        val here = resolve(uid)
        val mine = lists[here]
        when {
            mine == null -> lists[here] = SharedList.parse(JSONObject(theirs.toJson().toString()))
            // It does not know yet that they are one: its deletion was about the other half.
            here != uid && theirs.deleted -> Unit
            else -> found += mine.merge(here, theirs)
        }
    }
    for ((uid, theirs) in other.lists) theirs.into?.let { unite(uid, it) }
    return found
}

/** Lists of the other device that are one of this phone's, before they have met: theirs to mine. */
fun SyncLocal.twins(remote: SharedState): List<Pair<String, String>> {
    val known = remote.lists.keys.map(shared::resolve).toHashSet()
    val free = shared.lists.filter { (uid, list) ->
        // Someone who has both means two different lists.
        uid != SyncMerge.FAVORITES && !list.deleted && list.into == null && uid in ids && uid !in known
    }.toMutableMap()
    val found = mutableListOf<Pair<String, String>>()
    for ((uid, list) in remote.lists) {
        if (list.deleted || list.into != null || uid in shared.lists) continue
        val twin = free.entries.firstOrNull { same(it.value, list) }?.key ?: continue
        free.remove(twin)
        found += uid to twin
    }
    return found
}
