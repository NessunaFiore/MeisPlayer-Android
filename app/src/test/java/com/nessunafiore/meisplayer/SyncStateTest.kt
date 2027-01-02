package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.sync.SharedState
import com.nessunafiore.meisplayer.sync.SharedTrack
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The vectors in resources/sync come from merging on the desktop (sync/state.rs). */
class SyncStateTest {
    private fun vector(name: String) = javaClass.getResource("/sync/$name.json")!!.readText()
    private fun state(name: String) = SharedState.parse(vector(name))

    // org.json has no deep equality: compare with the keys in order.
    private fun canonical(value: Any?): String = when (value) {
        is JSONObject -> value.keys().asSequence().toList().sorted().joinToString(",", "{", "}") { "$it:${canonical(value.get(it))}" }
        is org.json.JSONArray -> (0 until value.length()).joinToString(",", "[", "]") { canonical(value.get(it)) }
        else -> value.toString()
    }

    private fun assertSame(expected: String, actual: SharedState) =
        assertEquals(canonical(JSONObject(expected)), canonical(JSONObject(actual.toJson())))

    @Test
    fun keepsEverythingTheDesktopWrote() = assertSame(vector("mine"), state("mine"))

    @Test
    fun mergesExactlyAsTheDesktop() = assertSame(vector("merged"), state("mine").apply { merge(state("theirs")) })

    @Test
    fun listsAndHistoryAgreeInAnyOrder() {
        val one = state("mine").apply { merge(state("theirs")) }
        val other = state("theirs").apply { merge(state("mine")) }
        assertEquals(one.lists.keys, other.lists.keys)
        assertEquals(one.lists.getValue("favorites").live(), other.lists.getValue("favorites").live())
        assertEquals(one.plays.keys, other.plays.keys)
    }

    @Test
    fun onlyStreamingSongsTravelAndComeBack() {
        val song = Track.stream("abc", "Song", "Artist", "", 200_000, "https://img/x")
        val back = SharedTrack.toTrack(SharedTrack.from(song)!!)!!
        assertEquals(song, back)
        assertNull(SharedTrack.from(Track("local:1", "File", "A", uri = "content://1")))
        assertNull(SharedTrack.from(song.copy(coverUrl = "content://c"))!!.opt("coverUrl").takeIf { it != JSONObject.NULL })
    }
}
