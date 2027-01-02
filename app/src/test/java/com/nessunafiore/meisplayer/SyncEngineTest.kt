package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.sync.Playing
import com.nessunafiore.meisplayer.sync.SharedState
import com.nessunafiore.meisplayer.sync.SyncEngine
import com.nessunafiore.meisplayer.sync.SyncKeys
import com.nessunafiore.meisplayer.sync.SyncLocal
import com.nessunafiore.meisplayer.sync.SyncRefused
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncEngineTest {
    private val server = MemoryMailbox()
    private var clock = 1_000_000L
    private fun song(id: String) = Track.stream(id, id, "A", "", 200_000, null)
    private fun engine(phone: FakePhone, name: String) =
        SyncEngine(CoroutineScope(Dispatchers.Unconfined), phone, phone, server, name, Dispatchers.Unconfined) { clock.also { clock += 1_000 } }

    private val a = FakePhone()
    private val b = FakePhone()
    private val one = engine(a, "One")
    private val two = engine(b, "Two")

    private fun join() {
        one.create()
        assertTrue(two.join(one.link()!!))
    }

    private fun round() = runBlocking { one.sync(); two.sync(); one.sync() }

    @Test
    fun listsFavoritesHistoryAndSettingsReachThePhoneThatWasOff() = runBlocking {
        a.setTracks(1, listOf(song("x"), song("y")))
        a.setTracks(a.createList("Road", null), listOf(song("z")))
        a.history!! += 50L to song("x")
        a.settings["theme"] = "cafe"
        b.setTracks(1, listOf(song("w")))
        join()
        assertEquals(setOf("ytmusic:w", "ytmusic:x", "ytmusic:y"), b.favorites().toSet())
        assertEquals(listOf("ytmusic:z"), b.named("Road").tracks.map { it.id })
        assertEquals(listOf(50L to song("x")), b.history)
        assertEquals("cafe", b.settings["theme"])
        one.sync()
        assertEquals(3, a.favorites().size)
        assertEquals(1, a.history!!.size)
    }

    @Test
    fun removalsTravelAndNothingComesBack() {
        a.setTracks(1, listOf(song("x"), song("y")))
        val road = a.createList("Road", null)
        join()
        b.setTracks(1, listOf(song("y")))
        a.deleteList(road)
        round()
        round()
        assertEquals(listOf("ytmusic:y"), a.favorites())
        assertEquals(listOf("ytmusic:y"), b.favorites())
        assertTrue(b.names().isEmpty())
        // The same name again is a new list, not the deleted one.
        b.createList("Road", null)
        round()
        round()
        assertEquals(listOf("Road"), a.names())
    }

    @Test
    fun aNameChangedOnBothIsOfferedOnceAndTheAnswerReachesTheOther() {
        val road = a.createList("Road", null)
        join()
        round()
        a.renameList(road, "Trip")
        b.renameList(b.named("Road").id, "Drive")
        runBlocking { one.sync(); two.sync() }
        val conflict = two.state.value.conflicts.single()
        assertEquals(listOf("Drive", "Trip"), conflict.options.map { it.value })
        assertEquals(listOf("Two", "One"), conflict.options.map { it.device })
        assertEquals(listOf("Drive"), b.names())
        two.choose(conflict.key, 1)
        assertEquals(listOf("Trip"), b.names())
        assertTrue(two.state.value.conflicts.isEmpty())
        runBlocking { two.sync(); one.sync() }
        assertEquals(listOf("Trip"), a.names())
        assertTrue(one.state.value.conflicts.isEmpty())
    }

    @Test
    fun aFileStaysAsTheSongItIsAndOneNobodyHasKeepsItsPlace() {
        val downloaded = Track("local:1", "Downloaded", "A", durationMs = 100, uri = "content://1")
        val matched = Track("local:2", "x", "A", durationMs = 199_000, uri = "content://2")
        val own = Track("local:3", "Mine", "A", uri = "content://3")
        a.downloads["content://1"] = "down"
        a.setTracks(1, listOf(own, downloaded, matched))
        b.setTracks(1, listOf(song("x")))
        join()
        round()
        assertEquals(setOf("local:1", "local:2", "local:3"), a.favorites().toSet())
        assertEquals(setOf("ytmusic:down", "ytmusic:x"), b.favorites().toSet())
        assertFalse(a.state!!.contains("content://"))
        b.setTracks(1, listOf(song("down")))
        round()
        assertEquals(setOf("local:1", "local:3"), a.favorites().toSet())
    }

    @Test
    fun aSyncIsOneRequestAndWhatArrivedAsksForNoOther() = runBlocking {
        join()
        // What the other brought goes back once, with a sync that happens anyway.
        repeat(2) { one.sync() }
        two.sync()
        server.taken()
        repeat(3) { one.sync(); assertEquals(1 to 0, server.taken()) }
        a.createList("Road", null)
        one.sync()
        assertEquals(1 to 1, server.taken())
        two.sync()
        assertEquals(1 to 0, server.taken())
        assertEquals(listOf("Road"), b.names())
        assertNull("no reason for another request", two.watch.due)
    }

    @Test
    fun aCopyTheServerLostIsLeftAgain() = runBlocking {
        join()
        one.sync()
        server.copies.clear()
        one.sync()
        assertEquals(1, server.copies.size)
    }

    @Test
    fun clearingTheHistoryTravelsButKeepingNoneDoesNot() = runBlocking {
        a.history!! += 50L to song("x")
        join()
        b.history = null
        two.sync()
        one.sync()
        assertEquals(1, a.history!!.size)
        b.history = mutableListOf(50L to song("x"))
        two.sync()
        b.history!!.clear()
        two.historyCleared()
        two.sync()
        one.sync()
        assertTrue(a.history!!.isEmpty())
    }

    @Test
    fun anUnknownSettingIsLeftAloneAndNotSentBack() = runBlocking {
        a.settings["theme"] = "from-a-newer-version"
        join()
        round()
        assertEquals("rosa", b.settings["theme"])
        assertEquals("from-a-newer-version", a.settings["theme"])
    }

    @Test
    fun whatPlayedThereIsOfferedOnceAndContinues() = runBlocking {
        join()
        a.now = Playing(listOf(song("x")), 5_000, true)
        one.sync()
        two.sync()
        assertEquals("One", two.state.value.offer!!.device)
        two.answer(true)
        assertEquals(listOf(song("x")) to 5_000L, b.continued)
        two.sync()
        assertNull(two.state.value.offer)
    }

    @Test
    fun aFailureIsShownAndLoggedAndABusyServerIsLeftAlone() = runBlocking {
        join()
        server.down = true
        one.sync()
        assertTrue(one.state.value.failed)
        assertTrue(a.logged.single().contains("IOException"))
        server.down = false
        one.sync()
        assertFalse(one.state.value.failed)
        server.refusal = SyncRefused(503)
        server.taken()
        repeat(5) { one.sync() }
        assertEquals("asked once, then rested", 1, server.taken().first)
    }

    @Test
    fun theComputerHandsOverItsKeyButDoesNotReplaceAPastedGroup() {
        one.create()
        two.adopt(one.link()!!)
        assertEquals(one.link(), two.link())
        two.unlinked()
        assertNull(two.link())
        assertEquals(1, server.copies.size)
        val pasted = SyncKeys.toLink(ByteArray(32) { 5 })
        assertTrue(two.join(pasted))
        two.adopt(one.link()!!)
        assertEquals(pasted, two.link())
        two.unlinked()
        assertEquals(pasted, two.link())
    }

    private fun renewed(): String {
        val keys = SyncKeys.of(SyncKeys.fromLink(one.link()!!)!!)
        val notice = SharedState().apply { moved["phone"] = "box" }
        server.exchange(keys, "computer", emptyMap(), keys.seal("computer", notice.toJson()))
        return SyncKeys.toLink(ByteArray(32) { 7 })
    }

    @Test
    fun whenTheKeyChangesWhoStaysFollowsWithWhatItHad() = runBlocking {
        a.setTracks(1, listOf(song("x")))
        join()
        val next = renewed()
        a.box = next
        one.sync()
        assertEquals(next, one.link())
        assertEquals(listOf("ytmusic:x"), a.favorites())
        val moved = SyncKeys.of(SyncKeys.fromLink(next)!!)
        assertNotNull(server.copies.keys.singleOrNull { it.first == moved.vault })
    }

    @Test
    fun whenTheKeyChangesWhoWasRemovedIsOutAndKeepsItsLists() = runBlocking {
        b.setTracks(1, listOf(song("x")))
        join()
        renewed()
        two.sync()
        assertNull(two.link())
        assertTrue(two.state.value.moved)
        assertEquals(setOf("phone"), b.removedBy?.keys)
        assertEquals(listOf("ytmusic:x"), b.favorites())
        // Still told after the app is opened again, until the user reads it.
        val again = engine(b, "Two")
        again.begin()
        assertTrue(again.state.value.moved)
        again.understood()
        assertFalse(engine(b, "Two").also { it.begin() }.state.value.moved)
    }

    @Test
    fun leavingRemovesTheCopyAndForgets() {
        join()
        one.leave()
        assertEquals(1, server.copies.size)
        assertNull(one.link())
        assertFalse(SyncLocal.parse(a.state).active)
        assertFalse(one.state.value.linked)
        assertNull(SyncKeys.fromLink("junk"))
    }
}
