package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.sync.Playing
import com.nessunafiore.meisplayer.sync.SyncEngine
import com.nessunafiore.meisplayer.sync.SyncRefused
import com.nessunafiore.meisplayer.sync.SyncWatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ways of losing or repeating something that ordinary use runs into. */
class SyncLostTest {
    private val server = MemoryMailbox()
    private var clock = 1_000_000L
    private fun song(id: String) = Track.stream(id, id, "A", "", 200_000, null)
    private fun engine(phone: FakePhone, name: String) =
        SyncEngine(CoroutineScope(Dispatchers.Unconfined), phone, phone, server, name, Dispatchers.Unconfined) { clock.also { clock += 1_000 } }

    private val a = FakePhone()
    private val b = FakePhone()
    private val one = engine(a, "One")
    private val two = engine(b, "Two")
    private fun join() { one.create(); assertTrue(two.join(one.link()!!)) }
    private fun round() = runBlocking { one.sync(); two.sync(); one.sync() }

    @Test
    fun keepingAHistoryAgainDoesNotClearTheOthers() {
        a.history!! += 500L to song("x")
        b.history = null
        join()
        round()
        b.history = mutableListOf()
        runBlocking { two.sync(); one.sync() }
        assertEquals(1, a.history!!.size)
        assertEquals(1, b.history!!.size)
    }

    @Test
    fun aClearedHistoryStaysClearedAfterPlayingSomething() {
        a.history!! += 500L to song("x")
        join()
        round()
        b.history!!.clear()
        two.historyCleared()
        val later = clock / 1000 + 100
        b.history!! += later to song("y")
        runBlocking { two.sync(); one.sync() }
        assertEquals(listOf(later), b.history!!.map { it.first })
        assertEquals(listOf(later), a.history!!.map { it.first })
    }

    @Test
    fun anImportDeletedAndMadeAgainSurvivesEverywhere() {
        var list = a.createList("Top", "PL1")
        a.setTracks(list, listOf(song("x")))
        join()
        round()
        // Several times: the order of the ids, which is random, must not matter.
        repeat(8) {
            clock += SyncWatch.DAY
            a.deleteList(list)
            runBlocking { one.sync() }
            list = a.createList("Top", "PL1")
            a.setTracks(list, listOf(song("x")))
            round()
            round()
            assertEquals(listOf("Top"), a.names())
            assertEquals(listOf("Top"), b.names())
            assertEquals(1, b.named("Top").tracks.size)
        }
    }

    @Test
    fun anOldDeletionDoesNotTakeAListMadeOffline() {
        join()
        val gym = a.createList("Gym", null)
        a.setTracks(gym, listOf(song("x")))
        runBlocking { one.sync() }
        a.deleteList(gym)
        runBlocking { one.sync() }
        b.setTracks(b.createList("Gym", null), listOf(song("y")))
        runBlocking { two.sync(); one.sync() }
        assertEquals(listOf("ytmusic:y"), b.named("Gym").tracks.map { it.id })
        assertEquals(listOf("ytmusic:y"), a.named("Gym").tracks.map { it.id })
    }

    @Test
    fun aRenamedListThatArrivedAnotherWayIsNotRepeated() {
        join()
        val old = a.createList("Old", null)
        a.setTracks(old, listOf(song("x")))
        runBlocking { one.sync() }
        a.renameList(old, "New")
        runBlocking { one.sync() }
        b.setTracks(b.createList("New", null), listOf(song("x"), song("y")))
        round()
        round()
        for (phone in listOf(a, b)) assertEquals(2, phone.named("New").tracks.size)
    }

    @Test
    fun comingBackDoesNotBringBackWhatWasRemoved() {
        a.setTracks(1, listOf(song("x"), song("y")))
        join()
        two.leave()
        a.setTracks(1, listOf(song("y")))
        runBlocking { one.sync() }
        assertTrue(two.join(one.link()!!))
        runBlocking { one.sync() }
        assertEquals(listOf("ytmusic:y"), a.favorites())
        assertEquals(listOf("ytmusic:y"), b.favorites())
    }

    @Test
    fun whatIsDeletedOutOfTheGroupIsNotDeletedForTheGroup() {
        a.setTracks(a.createList("Gym", null), listOf(song("x")))
        join()
        two.leave()
        b.deleteList(b.named("Gym").id)
        assertTrue(two.join(one.link()!!))
        runBlocking { one.sync() }
        for (phone in listOf(a, b)) assertEquals(1, phone.named("Gym").tracks.size)
    }

    @Test
    fun aThemeWithoutInternetNeitherAsksNorInsists() {
        join()
        server.taken()
        a.offline = true
        one.watch.look(clock, one.fingerprint(), false)
        a.createList("Road", null)
        one.watch.look(clock, one.fingerprint(), false)
        assertNotNull(one.watch.due)
        runBlocking { one.sync() }
        assertNull("nothing left to wake up for", one.watch.due)
        assertEquals(0, server.taken().first)
    }

    @Test
    fun startingAgainAndAgainDoesNotAskEveryTime() = runBlocking {
        join()
        server.taken()
        repeat(5) { engine(a, "One").begin() }
        assertEquals(0, server.taken().first)
        clock += 6 * SyncWatch.MINUTE
        engine(a, "One").begin()
        assertEquals(1, server.taken().first)
        // Changed and closed before it was sent.
        a.createList("Road", null)
        val again = engine(a, "One")
        again.begin()
        again.watch.look(clock, again.fingerprint(), false)
        assertNotNull(again.watch.due)
    }

    /** Seen on a real phone: a favorite, ten seconds, the app swiped away and the other device opened. */
    @Test
    fun aFavoriteReachesTheServerBeforeTheAppIsSwipedAway() = runBlocking {
        join()
        clock += SyncWatch.MINUTE / 2
        one.watch.look(clock, one.fingerprint(), false)
        a.setTracks(1, listOf(song("x")))
        val changed = clock
        one.watch.look(changed, one.fingerprint(), false)
        assertTrue("${one.watch.due!! - changed}", one.watch.due!! - changed <= 6 * SyncWatch.SECOND)
        one.sync()
        val opened = engine(b, "Two")
        opened.launched()
        opened.begin()
        assertEquals(listOf("ytmusic:x"), b.favorites())
    }

    /** Seen on a real phone: paused, swiped away at once, and the place was lost. */
    @Test
    fun whereItWasLeftSurvivesTheAppBeingEnded() = runBlocking {
        join()
        one.sync()
        a.now = Playing(listOf(song("x")), 1_000, true)
        one.sync()
        a.now = Playing(listOf(song("x")), 90_000, false)
        one.remember()
        // Another process, where nothing has been played.
        a.now = null
        clock += SyncWatch.MINUTE
        engine(a, "One").run { launched(); begin() }
        two.sync()
        assertEquals(90_000L, two.state.value.offer!!.positionMs)
    }

    @Test
    fun endingTheAppSendsWhereTheMusicWasOnce() = runBlocking {
        join()
        a.now = Playing(listOf(song("x")), 1_000, true)
        one.sync()
        a.now = Playing(listOf(song("x")), 70_000, false)
        server.taken()
        one.ending(heard = true)
        assertEquals(1, server.taken().first)
        two.sync()
        assertEquals(70_000L, two.state.value.offer!!.positionMs)
        server.taken()
        one.ending(heard = false)
        assertEquals("nothing was playing: nothing to ask", 0, server.taken().first)
    }

    @Test
    fun theUserKnowsWhenTheDayIsUsedUp() = runBlocking {
        join()
        repeat(SyncWatch.DAILY + 1) { one.sync() }
        assertTrue(one.state.value.spent)
        assertFalse(one.state.value.failed)
        one.sync(asked = true)
        assertFalse(one.state.value.spent)
    }

    @Test
    fun aBusyServerIsLeftAloneAlsoAfterStartingAgain() = runBlocking {
        join()
        server.refusal = SyncRefused(429, "error code: 1027")
        one.sync()
        server.taken()
        engine(a, "One").sync(true)
        assertEquals(0, server.taken().first)
    }

    @Test
    fun whatChangesWhileItSyncsGoesInTheNextOne() = runBlocking {
        join()
        server.during = { a.setTracks(1, listOf(song("late"))) }
        one.sync()
        server.during = {}
        assertEquals(listOf("ytmusic:late"), a.favorites())
        assertNotNull(one.watch.due)
        one.sync()
        two.sync()
        assertEquals(listOf("ytmusic:late"), b.favorites())
        assertFalse(one.state.value.failed)
    }
}
