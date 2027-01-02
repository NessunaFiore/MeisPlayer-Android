package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.sync.Slot
import com.nessunafiore.meisplayer.sync.SlotStore
import com.nessunafiore.meisplayer.sync.SyncKeys
import java.io.IOException

/** The slot API of party-server, in memory. */
class MemorySlots : SlotStore {
    val slots = linkedMapOf<String, String>()
    val failing = mutableSetOf<String>()
    val reads = mutableListOf<String>()
    var puts = 0
    var down = false
    private val revisions = mutableMapOf<String, Int>()

    private fun up() {
        if (down) throw IOException("down")
    }

    override fun devices(keys: SyncKeys): List<Slot> {
        up()
        return slots.keys.map { Slot(it, "${revisions[it] ?: 0}") }
    }

    override fun get(keys: SyncKeys, device: String): String? {
        up()
        reads += device
        if (device in failing) throw IOException("timeout")
        return slots[device]
    }

    override fun put(keys: SyncKeys, device: String, sealed: String) {
        up()
        puts++
        revisions[device] = (revisions[device] ?: 0) + 1
        slots[device] = sealed
    }

    override fun delete(keys: SyncKeys, device: String) {
        up()
        slots.remove(device)
    }
}
