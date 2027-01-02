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

/** The user deleted it here: under every name this phone knows for it. */
fun SharedState.delete(uid: String) {
    val here = resolve(uid)
    val known = lists.keys.filter { resolve(it) == here }
    lists.getOrPut(here) { SharedList() }.run { clear(); ends += known + here }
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
    list.merge(keep, moved)
    lists[gone] = SharedList(into = keep)
}

/** Every device must come to the same result, whatever order the copies came in. */
fun SharedState.tidy() {
    for ((here, ids) in lists.keys.groupBy(::resolve)) {
        for (uid in ids) if (uid != here) lists[uid]?.into = here
        val list = lists[here] ?: continue
        list.deleted = list.ends.containsAll(ids)
        if (list.deleted) list.clear()
    }
}

internal fun SharedState.mergeLists(other: SharedState): List<Conflict> {
    val found = mutableListOf<Conflict>()
    for ((uid, theirs) in other.lists) {
        if (theirs.into != null) continue
        val here = resolve(uid)
        val mine = lists[here]
        if (mine == null) lists[here] = SharedList.parse(JSONObject(theirs.toJson().toString()))
        else found += mine.merge(here, theirs)
    }
    for ((uid, theirs) in other.lists) theirs.into?.let { unite(uid, it) }
    tidy()
    return found.filter { lists[it.list]?.deleted == false }
}

private fun SharedState.alive(uid: String) = lists[resolve(uid)]?.takeUnless { it.deleted }

/** Lists of the other device that are one of this phone's: theirs to mine. */
fun SyncLocal.twins(remote: SharedState): List<Pair<String, String>> {
    val free = shared.lists.filter { (uid, list) ->
        uid != SyncMerge.FAVORITES && !list.deleted && list.into == null && uid in ids
    }.toSortedMap()
    val found = mutableListOf<Pair<String, String>>()
    for ((uid, theirs) in remote.lists) {
        if (theirs.deleted || theirs.into != null || uid == SyncMerge.FAVORITES) continue
        val here = shared.resolve(uid)
        val known = shared.alive(uid)
        // Deleted here: what has its name now is another one.
        if (known == null && here in shared.lists) continue
        val twin = free.entries.firstOrNull { (id, mine) ->
            val there = remote.alive(id)
            id != here && same(mine, theirs) &&
                // Two that both devices already tell apart are two.
                !(known != null && there != null) &&
                // So are two with one name on the same device.
                !(known != null && same(known, mine)) && !(there != null && same(there, theirs))
        }?.key ?: continue
        free.remove(twin)
        found += uid to twin
    }
    return found
}
