package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.sync.Playing
import com.nessunafiore.meisplayer.sync.SyncEngine
import com.nessunafiore.meisplayer.sync.SyncHost
import com.nessunafiore.meisplayer.sync.SyncKeys
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncEngineTest {
    private class Phone : SyncHost {
        var group: String? = null
        val values = mutableMapOf<String, String>()
        var now: Playing? = null
        var continued: Pair<List<Track>, Long>? = null
        val logged = mutableListOf<String>()
        override fun group() = group
        override fun saveGroup(value: String) { group = value }
        override fun read(key: String) = values[key]
        override fun write(key: String, value: String?) { if (value == null) values.remove(key) else values[key] = value }
        override fun forget() = values.clear()
        override suspend fun playing() = now
        override fun takeOver(tracks: List<Track>, positionMs: Long) { continued = tracks to positionMs }
        override fun log(message: String) { logged += message }
    }

    private val server = MemorySlots()
    private var clock = 1_000L
    private fun song(id: String) = Track.stream(id, id, "A", "", 200_000, null)
    private fun engine(phone: Phone, name: String) =
        SyncEngine(CoroutineScope(Dispatchers.Unconfined), phone, server, name, Dispatchers.Unconfined) { clock++ }

    private fun pair(): Pair<Pair<Phone, SyncEngine>, Pair<Phone, SyncEngine>> {
        val a = Phone()
        val b = Phone()
        val first = engine(a, "One")
        first.create()
        val second = engine(b, "Two")
        assertTrue(second.join(first.link()!!))
        return (a to first) to (b to second)
    }

    @Test
    fun uploadsOnceAndOffersOnTheOtherSide() = runBlocking {
        val (one, two) = pair()
        one.first.now = Playing(listOf(song("a")), 5_000, true)
        one.second.sync()
        val puts = server.puts
        one.second.sync()
        assertEquals("nothing moved, nothing uploaded", puts, server.puts)
        two.second.sync()
        assertEquals("One", two.second.state.value.offer!!.device)
        assertTrue(two.second.state.value.synced)
    }

    @Test
    fun answeringPlaysItAndItDoesNotComeBack() = runBlocking {
        val (one, two) = pair()
        one.first.now = Playing(listOf(song("a")), 5_000, true)
        one.second.sync()
        two.second.sync()
        two.second.answer(true)
        assertEquals(listOf(song("a")) to 5_000L, two.first.continued)
        two.second.sync()
        assertNull(two.second.state.value.offer)
    }

    @Test
    fun aFailureIsShownAndLoggedAndRecovers() = runBlocking {
        val (one, _) = pair()
        server.down = true
        one.second.sync()
        assertTrue(one.second.state.value.failed)
        assertTrue(one.first.logged.single().contains("IOException"))
        server.down = false
        one.first.now = Playing(listOf(song("a")), 1, true)
        one.second.sync()
        assertFalse(one.second.state.value.failed)
    }

    @Test
    fun aDeviceThatCannotBeReadShowsAsAFailure() = runBlocking {
        val (one, two) = pair()
        one.first.now = Playing(listOf(song("a")), 1, true)
        one.second.sync()
        server.failing += server.slots.keys
        two.second.sync()
        assertTrue(two.second.state.value.failed)
    }

    @Test
    fun aDeviceWithAFastClockDoesNotHideTheOthers() = runBlocking {
        val (one, two) = pair()
        one.first.now = Playing(listOf(song("a")), 1, true)
        clock = 90_000
        one.second.sync()
        clock = 2_000
        two.second.sync()
        two.second.answer(false)
        val third = Phone()
        val other = engine(third, "Three")
        assertTrue(other.join(one.second.link()!!))
        third.now = Playing(listOf(song("b")), 1, true)
        clock = 3_000
        other.sync()
        two.second.sync()
        assertEquals("Three", two.second.state.value.offer?.device)
    }

    @Test
    fun leavingRemovesTheSlotAndForgets() = runBlocking {
        val (one, _) = pair()
        one.first.now = Playing(listOf(song("a")), 1, true)
        one.second.sync()
        val slots = server.slots.size
        one.second.leave()
        assertEquals(slots - 1, server.slots.size)
        assertNull(one.second.link())
        assertTrue(one.first.values.isEmpty())
        assertFalse(one.second.state.value.linked)
        assertFalse(SyncKeys.fromLink("junk") != null)
    }
}
