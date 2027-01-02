package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.sync.Mailbox
import com.nessunafiore.meisplayer.sync.PhoneList
import com.nessunafiore.meisplayer.sync.Playing
import com.nessunafiore.meisplayer.sync.Reply
import com.nessunafiore.meisplayer.sync.Slot
import com.nessunafiore.meisplayer.sync.SyncData
import com.nessunafiore.meisplayer.sync.SyncHost
import com.nessunafiore.meisplayer.sync.SyncKeys
import com.nessunafiore.meisplayer.sync.SyncRefused
import java.io.IOException

/** The mailbox of party-server, in memory, counting what it is asked. */
class MemoryMailbox : Mailbox {
    /** Copies by mailbox and device. */
    val copies = linkedMapOf<Pair<String, String>, Pair<Long, String>>()
    var requests = 0
    var uploads = 0
    var down = false
    var refusal: SyncRefused? = null
    /** What happens on the phone while the request is on its way. */
    var during: () -> Unit = {}
    private var number = 100L

    override fun exchange(keys: SyncKeys, device: String, seen: Map<String, Long>, copy: String?): Reply {
        requests++
        if (down) throw IOException("down")
        refusal?.let { throw it }
        during()
        if (copy != null) {
            uploads++
            copies[keys.vault to device] = ++number to copy
        }
        val others = copies.filterKeys { it.first == keys.vault && it.second != device }
        return Reply(copies[keys.vault to device]?.first ?: 0, others.map { (id, c) -> Slot(id.second, c.first, c.second.takeIf { seen[id.second] != c.first }) })
    }

    override fun delete(keys: SyncKeys, device: String) {
        if (down) throw IOException("down")
        copies.remove(keys.vault to device)
    }

    /** Requests and uploads since the last time. */
    fun taken() = (requests to uploads).also { requests = 0; uploads = 0 }
}

/** A phone without Android: its lists, history and settings in memory. */
class FakePhone : SyncHost, SyncData {
    var group: String? = null
    var state: String? = null
    var now: Playing? = null
    var continued: Pair<List<Track>, Long>? = null
    var box: String? = null
    val logged = mutableListOf<String>()
    override fun group() = group
    override fun saveGroup(value: String) { group = value }
    override fun load() = state
    override fun store(text: String?) { state = text }
    var offline = false
    override fun closed() = offline
    override fun openBox(boxes: Map<String, String>) = box
    override suspend fun playing() = now
    override fun takeOver(tracks: List<Track>, positionMs: Long) { continued = tracks to positionMs }
    override fun log(message: String) { logged += message }

    val lists = linkedMapOf(1L to PhoneList(1, "favorites", true, null, emptyList()))
    var history: MutableList<Pair<Long, Track>>? = mutableListOf()
    val settings = mutableMapOf<String, Any>("theme" to "rosa")
    val downloads = mutableMapOf<String, String>()
    var writes = 0
    var removedBy: Map<String, String>? = null
    override fun removed(boxes: Map<String, String>) { removedBy = boxes }
    override fun outline() = lists.values.joinToString("\n") { l -> "${l.id}:${l.name}:" + l.tracks.joinToString(",") { it.id } }
    override fun <T> atomically(block: () -> T) = block()
    override fun lists() = lists.values.toList()
    override fun createList(name: String, source: String?): Long {
        val id = lists.keys.max() + 1
        lists[id] = PhoneList(id, name, false, source, emptyList())
        return id
    }
    override fun renameList(id: Long, name: String) { lists[id]?.let { lists[id] = it.copy(name = name) } }
    override fun deleteList(id: Long) { lists.remove(id) }
    override fun setTracks(id: Long, tracks: List<Track>) { lists[id]?.let { lists[id] = it.copy(tracks = tracks) } }
    override fun plays() = history?.toList()
    override fun addPlays(plays: List<Pair<Long, Track>>) { history!! += plays }
    override fun clearPlays(until: Long) { history!!.removeAll { it.first <= until } }
    override fun settings() = settings.toMap()
    override fun isDefault(key: String, value: Any) = key == "theme" && value == "rosa"
    override fun applySetting(key: String, value: Any): Boolean {
        if (key == "theme" && value !in setOf("rosa", "cafe", "light")) return false
        return settings.put(key, value) != value
    }
    override fun videoOf(file: String) = downloads[file]
    override fun written() { writes++ }

    fun named(name: String) = lists.values.single { it.name == name }
    fun names() = lists.values.filterNot { it.favorites }.map { it.name }
    fun favorites() = lists.getValue(1).tracks.map { it.id }
}
