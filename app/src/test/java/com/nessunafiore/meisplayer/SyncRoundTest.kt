package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.sync.SharedState
import com.nessunafiore.meisplayer.sync.SyncKeys
import com.nessunafiore.meisplayer.sync.SyncRound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SyncRoundTest {
    private val keys = SyncKeys.of(ByteArray(32) { 1 })
    private fun song(id: String) = Track.stream(id, "Song $id", "Artist", "", 200_000, null)

    private fun state(name: String, id: String, position: Long, at: Long) =
        SharedState(name, SyncRound.resume(null, listOf(song(id)) to position, true, at))

    private fun offered(vararg remotes: SharedState, answered: List<String> = emptyList(), after: Long = 0) =
        SyncRound.offer(null, remotes.toList(), answered, after)

    @Test
    fun aPhoneSeesWhatTheComputerWasPlaying() {
        val server = MemorySlots()
        SyncRound.upload(server, keys, "pc", state("PC", "a", 61_000, 100))
        val offer = SyncRound.offer(null, SyncRound.others(server, keys, "phone", mutableMapOf()), emptyList(), 0)!!
        assertEquals("PC", offer.device)
        assertEquals(listOf(song("a")), offer.tracks)
        assertEquals(61_000L, offer.positionMs)
    }

    @Test
    fun downloadsOnlyWhatChangedAndSurvivesAFailingDevice() {
        val server = MemorySlots()
        val copies = mutableMapOf<String, Pair<String, SharedState>>()
        SyncRound.upload(server, keys, "phone", state("Phone", "x", 1, 1))
        SyncRound.upload(server, keys, "pc", state("PC", "a", 1, 100))
        SyncRound.upload(server, keys, "laptop", state("Laptop", "b", 1, 200))
        server.slots["broken"] = "not sealed"
        assertEquals(listOf("PC", "Laptop"), SyncRound.others(server, keys, "phone", copies).map { it.name })
        server.reads.clear()
        SyncRound.upload(server, keys, "pc", state("PC", "c", 1, 300))
        server.failing += "pc"
        // The copy read before stands in for the one that cannot be read now.
        assertEquals(listOf("PC", "Laptop"), SyncRound.others(server, keys, "phone", copies).map { it.name })
        assertEquals(listOf("pc", "broken"), server.reads)
    }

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
        val before = SyncRound.resume(null, listOf(song("a")) to 5L, true, 100)
        assertEquals(before, SyncRound.resume(before, listOf(file, song("b")) to 90_000L, true, 200))
        assertNull(SyncRound.resume(null, listOf(file, song("b")) to 90_000L, true, 200))
    }

    @Test
    fun onlyNewerPlaybackIsOffered() {
        val remotes = arrayOf(state("Old", "a", 1, 50), state("PC", "b", 1, 90))
        assertEquals("PC", offered(*remotes)!!.device)
        assertNull(SyncRound.offer(state("Phone", "z", 1, 95).resume, remotes.toList(), emptyList(), 0))
    }

    @Test
    fun anAnsweredListenStaysAnsweredAndANewOneIsOffered() {
        val first = offered(state("PC", "a", 1, 50))!!
        val answered = listOf(first.key)
        val same = SharedState("PC", SyncRound.resume(state("PC", "a", 1, 50).resume, listOf(song("a")) to 9L, true, 60))
        assertNull(offered(same, answered = answered, after = first.at))
        assertEquals("ytmusic:b", offered(state("PC", "b", 1, 70), answered = answered, after = first.at)!!.tracks[0].id)
        assertEquals("ytmusic:a", offered(state("PC", "a", 1, 80), answered = answered, after = first.at)!!.tracks[0].id)
        // A device that leaves does not bring back something older than what was answered.
        assertNull(offered(state("Old", "z", 1, 40), answered = answered, after = first.at))
    }
}
