package com.nessunafiore.meisplayer.sync

import com.nessunafiore.meisplayer.link.LinkCrypto
import com.nessunafiore.meisplayer.model.Track
import org.json.JSONObject
import kotlin.math.abs

/**
 * Brings this phone and the shared state together: notes what changed here, adds what the others
 * have and writes the result. Same rules as sync/capture.rs, twins.rs and apply.rs on the desktop.
 */
class SyncMerge(private val data: SyncData, private val local: SyncLocal, private val device: String, private val name: String, private val now: Long) {
    private val shared get() = local.shared

    /** Notes what changed here and returns this phone's copy, without adding anything. */
    fun prepare(playing: Playing?): SharedState {
        capture(playing, outside = !local.active)
        captureSettings(joining = false)
        return shared
    }

    /** Returns whether something changed on this phone. */
    fun exchange(remotes: List<SharedState>, playing: Playing?): Boolean {
        val back = !local.active && shared.family.isNotEmpty() && remotes.any { it.family == shared.family }
        val first = !local.active && !back
        if (first) {
            local.startOver()
            // Who joins takes the name of the group, so that whoever left still knows it.
            shared.family = remotes.map { it.family }.filter { it.isNotEmpty() }.minOrNull().orEmpty()
        }
        local.active = true
        capture(playing, outside = back)
        if (!first) captureSettings(joining = false)
        note(remotes.flatMap { remote ->
            val twins = local.twins(remote)
            shared.merge(remote).also {
                for ((theirs, mine) in twins) shared.unite(theirs, mine)
                shared.tidy()
            }
        })
        if (first) captureSettings(joining = true)
        return apply()
    }

    /** The user's answer to a clash. It counts as a new change, so no other device asks again. */
    fun choose(key: String, option: Int, playing: Playing?): Boolean {
        prepare(playing)
        note(emptyList())
        local.conflicts.firstOrNull { it.key == key }?.let { c ->
            local.conflicts = local.conflicts - c
            c.options.getOrNull(option)?.let { shared.set(c, it.value, device, now) }
        }
        return apply()
    }

    /** Keeps the clashes still waiting: an older one is settled once the value changes again. */
    private fun note(found: List<Conflict>) {
        val all = found.fold(local.conflicts) { kept, new -> kept.filterNot { it.samePlace(new) } + new }
        local.conflicts = all.filter { shared.stampOf(it)?.at == it.options[0].at }.takeLast(CONFLICTS)
    }

    // What changed here

    /** Where the music is on this phone. */
    fun place(playing: Playing?) {
        shared.resume = SyncRound.resume(shared.resume, playing?.let { p -> p.tracks.map(::online) to p.positionMs }, playing?.playing == true, now)
    }

    /** [outside]: what was removed here while out of the group is not a decision for the group. */
    private fun capture(playing: Playing?, outside: Boolean) {
        captureLists(outside)
        capturePlays()
        place(playing)
        shared.name = name
        shared.devices[device] = name
        if (shared.family.isEmpty()) shared.family = newId()
        shared.trim()
    }

    private fun captureLists(outside: Boolean) {
        val here = data.lists()
        // First the lists that are gone: a new one with the same name is not the same list.
        val gone = local.ids.filterValues { id -> here.none { it.id == id } }.keys.toList()
        for (uid in gone) {
            local.ids.remove(uid)
            if (!outside) shared.delete(uid)
        }
        for (mine in here) {
            val uid = when {
                mine.favorites -> FAVORITES
                else -> local.ids.entries.firstOrNull { it.value == mine.id }?.key ?: newId()
            }
            local.ids[uid] = mine.id
            val list = shared.lists.getOrPut(uid) { SharedList() }
            // Each language has its own word for favorites.
            if (!mine.favorites && list.name != mine.name) {
                list.name = mine.name
                list.named.touch(device, now)
            }
            list.source = list.source ?: mine.source
            captureSongs(list, mine.tracks, outside)
        }
    }

    private fun captureSongs(list: SharedList, tracks: List<Track>, outside: Boolean) {
        pair(tracks, list)
        val songs = LinkedHashMap<String, JSONObject>()
        for (track in tracks) travelling(track)?.let { songs.putIfAbsent(it.getString("id"), it) }
        val before = list.live()
        for ((id, song) in songs) {
            val item = list.items[id]
            if (item == null) {
                list.items[id] = SharedItem(Stamp().touch(device, now), false, song)
            } else if (item.removed) {
                item.removed = false
                item.track = song
                item.stamp.touch(device, now)
            }
        }
        if (outside) {
            list.order = before + songs.keys.filterNot(before::contains)
            return
        }
        for (id in before) if (id !in songs) list.items[id]?.let {
            it.removed = true
            it.stamp.touch(device, now)
        }
        // Adding or removing is not reordering: compare only what both have.
        val was = before.toHashSet()
        if (songs.keys.filter { it in was } != before.filter { it in songs }) list.orderedAt = maxOf(now, list.orderedAt + 1)
        list.order = songs.keys.toList()
    }

    private fun capturePlays() {
        val plays = data.plays() ?: return
        for ((at, track) in plays) if (at > shared.clearedAt) travelling(track)?.let { shared.addPlay(at, it) }
    }

    /** When [joining], this phone only adds what the group does not have. */
    private fun captureSettings(joining: Boolean) {
        for ((key, value) in data.settings()) {
            if (key !in SETTINGS) continue
            val setting = shared.settings[key]
            if (setting == null && data.isDefault(key, value)) {
                // Nothing to tell the others.
            } else if (setting == null) {
                // Without a count: whatever the user really chose on another device wins.
                shared.settings[key] = SharedSetting(if (joining) Stamp() else Stamp().touch(device, now), value)
            } else if (!joining && local.seen[key] != value && setting.value != value) {
                setting.value = value
                setting.stamp.touch(device, now)
            }
            local.seen[key] = value
        }
    }

    // A file of this phone and the online song it is

    private fun idOf(track: Track): String? = track.youtubeId?.let(Track::streamId)
        ?: local.stands[track.id]
        ?: track.uri?.let(data::videoOf)?.let(Track::streamId)?.also { local.stands[track.id] = it }

    /** The song as it travels: never the file. */
    private fun online(track: Track): Track {
        if (track.uri == null && track.youtubeId != null) return track
        val video = idOf(track)?.removePrefix(Track.streamId("")) ?: return track
        return Track.stream(video, track.title, track.artist, track.album, track.durationMs, "https://i.ytimg.com/vi/$video/hqdefault.jpg")
    }

    private fun travelling(track: Track): JSONObject? = SharedTrack.from(online(track))

    /** Pairs files with songs the list already has, so they are not added a second time. */
    private fun pair(tracks: List<Track>, list: SharedList) {
        val here = tracks.mapNotNull(::idOf).toHashSet()
        val free = list.live().filterNot { it in here }.toMutableList()
        for (file in tracks) {
            if (free.isEmpty() || idOf(file) != null) continue
            val twin = free.firstOrNull { alike(file, list.items.getValue(it).track!!) } ?: continue
            free.remove(twin)
            local.stands[file.id] = twin
        }
    }

    private fun alike(file: Track, song: JSONObject): Boolean {
        fun words(text: String) = text.trim().lowercase()
        val artist = song.optJSONArray("artists")?.optString(0).orEmpty()
        val length = song.optLong("durationMs")
        return words(file.title) == words(song.optString("title")) &&
            words(file.artist.substringBefore(", ")) == words(artist.substringBefore(", ")) &&
            (length == 0L || file.durationMs == 0L || abs(length - file.durationMs) <= SLACK_MS)
    }

    // Writing it here

    private fun apply(): Boolean {
        var changed = applyLists()
        changed = applyPlays() || changed
        for ((key, setting) in shared.settings) {
            if (key !in SETTINGS || data.settings()[key] == setting.value) continue
            if (data.applySetting(key, setting.value)) {
                data.settings()[key]?.let { local.seen[key] = it }
                changed = true
            }
        }
        return changed
    }

    /** A list that turned out to be another one: one of them stays here, with the songs of both. */
    private fun follow(here: MutableMap<Long, PhoneList>): Boolean {
        var changed = false
        for (uid in local.ids.keys.toList()) {
            val now = shared.resolve(uid)
            if (now == uid) continue
            val id = local.ids.remove(uid) ?: continue
            val stays = local.ids[now]
            if (stays == null) { local.ids[now] = id; continue }
            // The files only this phone has are in no copy: they move by hand.
            val own = here[id]?.tracks.orEmpty().filter { idOf(it) == null }
            here[stays]?.takeIf { own.isNotEmpty() }?.let { list ->
                val all = (list.tracks + own).distinctBy { it.id }
                data.setTracks(stays, all)
                here[stays] = list.copy(tracks = all)
            }
            data.deleteList(id)
            here.remove(id)
            changed = true
        }
        return changed
    }

    private fun applyLists(): Boolean {
        val here = data.lists().associateByTo(LinkedHashMap()) { it.id }
        val favorites = here.values.firstOrNull { it.favorites }
        var changed = follow(here)
        // First what is gone: an import made again takes the place of the one before.
        for (uid in local.ids.keys.toList()) if (uid != FAVORITES && shared.lists[uid]?.deleted == true) {
            val id = local.ids.remove(uid) ?: continue
            data.deleteList(id)
            here.remove(id)
            changed = true
        }
        for ((uid, list) in shared.lists) {
            if (list.into != null || (list.deleted && uid != FAVORITES)) continue
            var mine = if (uid == FAVORITES) favorites else local.ids[uid]?.let(here::get)
            if (mine == null) {
                val known = list.source?.let { s -> here.values.firstOrNull { it.source == s } }
                mine = known?.takeIf { it.id !in local.ids.values }
                    ?: list.source.takeIf { known == null }.let { PhoneList(data.createList(list.name, it), list.name, false, it, emptyList()) }
                here[mine.id] = mine
                changed = true
            }
            local.ids[uid] = mine.id
            if (!mine.favorites && mine.name != list.name) {
                data.renameList(mine.id, list.name)
                changed = true
            }
            changed = fill(mine, list) || changed
        }
        return changed
    }

    /** Rewrites the songs only if they differ, with this phone's files in place of the songs they are. */
    private fun fill(mine: PhoneList, list: SharedList): Boolean {
        pair(mine.tracks, list)
        val agreed = list.live()
        if (mine.tracks.mapNotNull(::idOf).distinct() == agreed) return false
        val held = LinkedHashMap<String, Track>()
        for (track in mine.tracks) idOf(track)?.let { held.putIfAbsent(it, track) }
        val result = agreed.mapNotNull { held[it] ?: list.items.getValue(it).track?.let(SharedTrack::toTrack) }.toMutableList()
        val alive = agreed.toHashSet()
        mine.tracks.forEachIndexed { at, track ->
            val id = idOf(track)
            // A file nobody else has keeps its place.
            if (held[id] !== track && (id == null || id in alive)) result.add(minOf(at, result.size), track)
        }
        data.setTracks(mine.id, result.distinctBy { it.id })
        return true
    }

    private fun applyPlays(): Boolean {
        val here = data.plays() ?: return false
        val stale = here.any { it.first <= shared.clearedAt }
        if (stale) data.clearPlays(shared.clearedAt)
        val known = here.filter { it.first > shared.clearedAt }.mapNotNull { (at, track) -> travelling(track)?.let { at to it.getString("id") } }.toHashSet()
        val missing = shared.plays.values.mapNotNull { play ->
            val track = play.optJSONObject("track") ?: return@mapNotNull null
            val at = play.optLong("at")
            if ((at to track.optString("id")) in known) null else SharedTrack.toTrack(track)?.let { at to it }
        }
        if (missing.isNotEmpty()) data.addPlays(missing)
        return stale || missing.isNotEmpty()
    }

    private fun newId() = LinkCrypto.random(12).joinToString("") { "%02x".format(it) }

    companion object {
        const val FAVORITES = "favorites"
        /** Settings that mean the same on every device. */
        val SETTINGS = setOf("language", "theme", "customPrimary", "customSecondary", "lyricsOnline")
        private const val CONFLICTS = 50
        /** Two versions of one recording may differ this much. */
        private const val SLACK_MS = 2_000L
    }
}
