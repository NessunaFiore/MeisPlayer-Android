package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.online.Ask
import com.nessunafiore.meisplayer.online.Change
import com.nessunafiore.meisplayer.online.Mirror
import com.nessunafiore.meisplayer.online.OnlineParty
import com.nessunafiore.meisplayer.online.RoomOver
import com.nessunafiore.meisplayer.online.RoomSocket
import com.nessunafiore.meisplayer.online.RoomState
import com.nessunafiore.meisplayer.player.Seen
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Los mismos casos que online/mirror.rs: las dos apps deben entender igual lo que hace el usuario. */
class OnlineTest {
    private fun seen(ids: String, current: String) = Seen(ids.split(' '), current, true)
    private val mirror = Mirror(listOf("s1" to "q1", "s2" to "q2", "s3" to "q3", "s4" to "q4"), seen("q1 q2 q3 q4", "q2"))
    private fun changes(ids: String, current: String = "q2") = mirror.changes(seen(ids, current))

    @Test fun nothingToSayWhenNothingChanged() {
        assertTrue(changes("q1 q2 q3 q4").isEmpty())
        assertTrue(mirror.changes(Seen()).isEmpty())
    }

    @Test fun nextPreviousAndJump() {
        assertEquals(listOf(Change.Next), changes("q1 q2 q3 q4", "q3"))
        assertEquals(listOf(Change.Previous), changes("q1 q2 q3 q4", "q1"))
        assertEquals(listOf(Change.Jump("s4")), changes("q1 q2 q3 q4", "q4"))
    }

    @Test fun addingRemovingAndMoving() {
        assertEquals(listOf(Change.Add("q9")), changes("q1 q2 q3 q4 q9"))
        assertEquals(listOf(Change.Remove("s3")), changes("q1 q2 q4"))
        assertEquals(listOf(Change.Move("s4", "s2")), changes("q1 q4 q2 q3"))
        assertEquals(listOf(Change.Move("s1", null)), changes("q2 q3 q4 q1"))
        // Una radio deja la que suena y cambia el resto: se agrega, no se borra lo de los demás.
        assertEquals(listOf(Change.Add("q9")), changes("q2 q9"))
        assertEquals(listOf(Change.Add("q8")), changes("q8 q9", "q8"))
    }

    @Test fun pausingSeekingAndFailing() {
        val now = seen("q1 q2 q3 q4", "q2").copy(positionMs = 9)
        assertEquals(listOf(Change.Pause), mirror.changes(now.copy(playing = false)))
        assertEquals(listOf(Change.Seek(9)), mirror.changes(now.copy(seeks = 1)))
        assertTrue(mirror.changes(now.copy(playing = null)).isEmpty())
        assertEquals(listOf(Change.Next), mirror.changes(now.copy(playing = false, ended = true)))
    }

    @Test fun acceptsTheCodeHoweverItIsWritten() {
        for (text in listOf("ABCD2345", " abcd-2345 ", "MEISPARTY:ABCD2345", "abcd 2345")) assertEquals("ABCD2345", OnlineParty.cleanCode(text))
        for (text in listOf("", "ABCD234", "ABCD/345", "../../ab")) assertNull(OnlineParty.cleanCode(text))
    }

    /** Contra el servidor publicado. */
    @Test fun talksToTheRealServer() {
        assumeTrue(System.getenv("MEIS_ONLINE") != null)
        runBlocking {
            withTimeout(40_000) {
                val http = RoomSocket.client(OkHttpClient())
                val (code, key) = RoomSocket.create(http)
                fun join(name: String, hostKey: Any = JSONObject.NULL) = JSONObject().put("t", "join").put("me", name.repeat(8)).put("name", name).put("hostKey", hostKey)
                val ana = RoomSocket.open(http, code, join("Ana", key))
                assertTrue(ana.messages.receive().getBoolean("host"))
                val luis = RoomSocket.open(http, code, join("Luis"))
                luis.say(Ask.Add(com.nessunafiore.meisplayer.link.LinkTrack("Una", listOf("X"), null, 1000, null, null, "abc12")).toJson())
                suspend fun nextRoom(): RoomState { while (true) { val o = ana.messages.receive(); if (o.getString("t") == "state") return RoomState.fromJson(o) } }
                var room = nextRoom()
                while (room.queue.isEmpty()) room = nextRoom()
                assertEquals("abc12", room.queue[0].track.audiusId)
                assertEquals("Luis", room.queue[0].by.name)
                assertTrue(room.playing && room.everywhere)
                ana.say(Ask.Close().toJson())
                val end = runCatching { while (true) luis.messages.receive() }.exceptionOrNull()
                assertTrue("$end", end is RoomOver)
                assertTrue(runCatching { RoomSocket.open(http, "ZZZZ9999", join("Ana")).messages.receive() }.exceptionOrNull() is RoomOver)
            }
        }
    }
}
