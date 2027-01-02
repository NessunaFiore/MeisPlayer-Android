package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.sync.SharedState
import com.nessunafiore.meisplayer.sync.SharedTrack
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The files in resources/sync are written by the desktop: see vectors_for_android in sync/clash_tests.rs. */
class SyncStateTest {
    private fun vector(name: String) = javaClass.getResource("/sync/$name.json")!!.readText()
    private fun state(name: String) = SharedState.parse(vector(name))

    // org.json has no deep equality: compare with the keys in order.
    private fun canonical(value: Any?): String = when (value) {
        is JSONObject -> value.keys().asSequence().toList().sorted().joinToString(",", "{", "}") { "$it:${canonical(value.get(it))}" }
        is JSONArray -> (0 until value.length()).joinToString(",", "[", "]") { canonical(value.get(it)) }
        else -> value.toString()
    }

    private fun assertSame(expected: String, actual: SharedState) =
        assertEquals(canonical(JSONObject(expected)), canonical(JSONObject(actual.toJson())))

    @Test
    fun keepsEverythingTheDesktopWrote() {
        assertSame(vector("mine"), state("mine"))
        assertSame(vector("theirs"), state("theirs"))
    }

    @Test
    fun mergesAndFindsTheSameClashesAsTheDesktop() {
        val merged = state("mine")
        val found = merged.merge(state("theirs"))
        assertSame(vector("merged"), merged)
        assertEquals(canonical(JSONArray(vector("conflicts"))), canonical(JSONArray(found.map { it.toJson() })))
    }

    @Test
    fun theOrderOfMergingDoesNotMatterAndItIsAskedOnce() {
        val one = state("mine").apply { merge(state("theirs")) }
        val other = state("theirs").apply { merge(state("mine")) }
        for (key in listOf("lists", "plays", "settings", "devices")) {
            assertEquals(canonical(JSONObject(one.toJson()).get(key)), canonical(JSONObject(other.toJson()).get(key)))
        }
        assertEquals(0, one.merge(state("theirs")).size)
    }

    @Test
    fun onlyOnlineSongsTravelAndComeBack() {
        val song = Track.stream("abc", "Song", "Artist", "", 200_000, "https://img/x")
        assertEquals(song, SharedTrack.toTrack(SharedTrack.from(song)!!))
        assertNull(SharedTrack.from(Track("local:1", "File", "A", uri = "content://1")))
        assertNull(SharedTrack.from(Track("audius:1", "Other", "A", videoId = "audius.1")))
        assertNull(SharedTrack.from(song.copy(coverUrl = "content://c"))!!.opt("coverUrl").takeIf { it != JSONObject.NULL })
    }
}
