package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.sync.Peer
import com.nessunafiore.meisplayer.sync.SyncLocal
import com.nessunafiore.meisplayer.sync.SyncRefused
import com.nessunafiore.meisplayer.sync.SyncRound
import com.nessunafiore.meisplayer.sync.SyncWatch
import com.nessunafiore.meisplayer.sync.SyncWatch.Companion.DAY
import com.nessunafiore.meisplayer.sync.SyncWatch.Companion.MINUTE
import com.nessunafiore.meisplayer.sync.SyncWatch.Companion.SECOND
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncRoundTest {
    private fun song(id: String) = Track.stream(id, "Song $id", "Artist", "", 200_000, null)

    private fun peer(name: String, id: String, position: Long, at: Long) =
        Peer(1, name, SyncRound.resume(null, listOf(song(id)) to position, true, at))

    private fun offered(vararg peers: Peer, answered: List<String> = emptyList(), after: Long = 0) =
        SyncRound.offer(null, peers.toList(), answered, after)

    @Test
    fun thePlaceMovesDateOnlyWhenItMoved() {
        val first = SyncRound.resume(null, listOf(song("a")) to 5L, true, 100)!!
        assertEquals(100L, SyncRound.resume(first, listOf(song("a")) to 5L, false, 200)!!.getLong("at"))
        val moved = SyncRound.resume(first, listOf(song("a")) to 6L, true, 200)!!
        assertEquals(200L to 100L, moved.getLong("at") to moved.getLong("since"))
        assertEquals(300L, SyncRound.resume(moved, listOf(song("b")) to 0L, true, 300)!!.getLong("since"))
        // Nothing playing, or only files of this phone: what was there stays.
        assertEquals(first, SyncRound.resume(first, null, false, 300))
        assertEquals(first, SyncRound.resume(first, listOf(Track("local:1", "F", "A", uri = "content://1")) to 0L, true, 300))
    }

    @Test
    fun aPausedPhoneThatNeverPublishedDoesNotClaimToBeTheLatest() =
        assertNull(SyncRound.resume(null, listOf(song("a")) to 5L, false, 100))

    @Test
    fun aLocalSongDoesNotLendItsPositionToTheNextOne() {
        val file = Track("local:1", "File", "A", uri = "content://1")
        assertNull(SyncRound.resume(null, listOf(file, song("b")) to 90_000L, true, 200))
    }

    @Test
    fun onlyNewerPlaybackIsOffered() {
        val peers = arrayOf(peer("Old", "a", 1, 50), peer("PC", "b", 1, 90))
        assertEquals("PC", offered(*peers)!!.device)
        assertNull(SyncRound.offer(peer("Phone", "z", 1, 95).resume, peers.toList(), emptyList(), 0))
    }

    @Test
    fun anAnsweredListenStaysAnsweredAndANewOneIsOffered() {
        val first = offered(peer("PC", "a", 1, 50))!!
        val answered = listOf(first.key)
        val same = Peer(1, "PC", SyncRound.resume(peer("PC", "a", 1, 50).resume, listOf(song("a")) to 9L, true, 60))
        assertNull(offered(same, answered = answered, after = first.at))
        assertEquals("ytmusic:b", offered(peer("PC", "b", 1, 70), answered = answered, after = first.at)!!.tracks[0].id)
        // A device that leaves does not bring back something older than what was answered.
        assertNull(offered(peer("Old", "z", 1, 40), answered = answered, after = first.at))
    }

    @Test
    fun nothingHappeningNeverAsksTheServer() {
        val watch = SyncWatch().apply { done(0, "a") }
        for (playing in listOf(false, true)) {
            for (s in 0 until DAY / SECOND step 30) assertFalse(watch.look(s * SECOND, "a", playing))
            assertNull(watch.due)
        }
    }

    @Test
    fun changesTravelTogetherAndPausingIsSoonButNotEveryTime() {
        val watch = SyncWatch().apply { done(0, "a") }
        val start = 10 * MINUTE
        watch.look(start, "b", false)
        watch.look(start + 6 * SECOND, "c", false)
        assertEquals(start + 11 * SECOND, watch.due)
        assertTrue(watch.look(start + 11 * SECOND, "c", false))
        watch.done(start + 11 * SECOND, "c")
        watch.look(start + 13 * SECOND, "c", true)
        watch.look(start + 20 * SECOND, "c", false)
        assertEquals("pausing is often leaving", start + 26 * SECOND, watch.due)
        watch.spent = 25
        watch.look(start + MINUTE, "c", true)
        watch.look(start + 2 * MINUTE, "c", false)
        assertEquals("five minutes after the last one", start + 11 * SECOND + 5 * MINUTE, watch.due)
        watch.look(start + 3 * MINUTE, "c", true)
        assertNull("playing again: it was not leaving", watch.due)
    }

    @Test
    fun changingThingsWithoutStoppingWaitsMoreEachTime() {
        val watch = SyncWatch()
        var syncs = 0
        // Half an hour adding a song every nine seconds.
        for (s in 0L until 30 * 60 step 3) if (watch.look(s * SECOND, "${s / 9}", false)) {
            watch.done(s * SECOND, "${s / 9}")
            syncs++
        }
        assertTrue("$syncs", syncs in 5..11)
        // Something on its own, later, goes at once.
        watch.look(60 * MINUTE, "x", false)
        assertTrue(watch.look(60 * MINUTE + 6 * SECOND, "x", false))
    }

    @Test
    fun theAllowanceIsPerDayAndLeavesSomeForTheUser() {
        val local = SyncLocal()
        repeat(SyncWatch.DAILY) { assertTrue(SyncWatch.spend(local, 5, false)) }
        assertFalse(SyncWatch.spend(local, 6, false))
        repeat(SyncWatch.EXTRA) { assertTrue(SyncWatch.spend(local, 7, true)) }
        assertFalse(SyncWatch.spend(local, 8, true))
        assertTrue(SyncWatch.spend(local, DAY, false))
    }

    @Test
    fun withoutQuotaItWaitsForTheNextDay() {
        val noon = 10 * DAY + DAY / 2
        assertEquals(11 * DAY, SyncRefused(429, "error code: 1027").restUntil(noon))
        assertEquals(noon + 2 * MINUTE, SyncRefused(429, "fast").restUntil(noon))
        assertEquals(noon + 60 * MINUTE, SyncRefused(503, "busy").restUntil(noon))
        assertNull(SyncRefused(409).restUntil(noon))
    }
}
