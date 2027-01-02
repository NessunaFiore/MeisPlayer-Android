package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.sync.SyncClient
import com.nessunafiore.meisplayer.sync.SyncEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Needs `npm run dev` in party-server; run with MEIS_SYNC_SERVER=http://127.0.0.1:8787. */
class SyncLiveTest {
    private fun phone(name: String): Pair<FakePhone, SyncEngine> {
        val server = System.getenv("MEIS_SYNC_SERVER")
        assumeTrue(server != null)
        val phone = FakePhone()
        return phone to SyncEngine(CoroutineScope(Dispatchers.Unconfined), phone, phone, SyncClient(OkHttpClient(), server!!), name, Dispatchers.Unconfined)
    }

    @Test
    fun twoPhonesMeetThroughARealServer() = runBlocking {
        val (a, one) = phone("One")
        val (b, two) = phone("Two")
        a.setTracks(1, listOf(Track.stream("abcdefghijk", "Song", "Artist", "", 200_000, null)))
        one.create()
        two.join(one.link()!!)
        assertFalse(a.logged.toString() + b.logged, one.state.value.failed || two.state.value.failed)
        assertEquals(a.favorites(), b.favorites())
        one.leave()
        two.leave()
    }

    /** Joins the group a desktop test left open: MEIS_SYNC_LINK. */
    @Test
    fun aPhoneReadsWhatAComputerLeft() = runBlocking {
        val link = System.getenv("MEIS_SYNC_LINK")
        assumeTrue(link != null)
        val (phone, engine) = phone("Phone")
        phone.setTracks(1, listOf(Track.stream("fromphone01", "Phone song", "Artist", "", 200_000, null)))
        engine.join(link!!)
        assertFalse(phone.logged.toString(), engine.state.value.failed)
        println("PHONE " + phone.names() + phone.favorites() + phone.settings + phone.history)
        assertEquals(listOf("Road"), phone.names())
    }
}
