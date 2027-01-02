package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.sync.SharedState
import com.nessunafiore.meisplayer.sync.SyncClient
import com.nessunafiore.meisplayer.sync.SyncKeys
import com.nessunafiore.meisplayer.sync.SyncRound
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Needs `npm run dev` in party-server; run with MEIS_SYNC_SERVER=http://127.0.0.1:8787. */
class SyncLiveTest {
    @Test
    fun twoPhonesMeetThroughARealServer() {
        val server = System.getenv("MEIS_SYNC_SERVER")
        assumeTrue(server != null)
        val client = SyncClient(OkHttpClient(), server)
        val keys = SyncKeys.of(ByteArray(32) { 9 })
        assertEquals(emptyList<SharedState>(), SyncRound.others(client, SyncKeys.of(ByteArray(32) { 8 }), "x", mutableMapOf()))
        val device = "a".repeat(32)
        val song = Track.stream("abc", "Song", "Artist", "", 200_000, null)
        SyncRound.upload(client, keys, device, SharedState("Phone", SyncRound.resume(null, listOf(song) to 5L, true, 100)))
        val seen = SyncRound.others(client, keys, "b".repeat(32), mutableMapOf())
        assertEquals("Phone", seen.single().name)
        println("SEALED " + client.get(keys, device))
        client.delete(keys, device)
        assertEquals(emptyList<String>(), client.devices(keys))
    }
}
