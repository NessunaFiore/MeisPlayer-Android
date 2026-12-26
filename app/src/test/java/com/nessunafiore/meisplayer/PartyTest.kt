package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.party.PartyQueue
import com.nessunafiore.meisplayer.party.PartyRoom
import com.nessunafiore.meisplayer.party.PartyServer
import com.nessunafiore.meisplayer.party.Response
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class PartyTest {
    @Test fun guestsSongsGoTogetherAndBeforeTheRest() {
        val waiting = listOf(3 to "a", 4 to "b", 5 to "c")
        assertEquals(3, PartyQueue.place(2, waiting, emptySet()))
        assertEquals(5, PartyQueue.place(2, waiting, setOf("a", "b")))
        assertEquals(1, PartyQueue.place(0, emptyList(), setOf("a")))
    }

    @Test fun repeatedSongsHaveDifferentIds() = assertEquals(listOf("a", "b", "a#2", "a#3"), PartyQueue.ids(listOf("a", "b", "a", "a")))

    @Test fun countsEachGuestOnceAndForgetsThem() {
        var now = 0L
        val room = PartyRoom { now }
        assertTrue(room.greet("1", " Ana\n "))
        assertFalse(room.greet("1", "Ana"))
        assertTrue(room.greet("2", "x".repeat(80)))
        assertEquals(listOf("Ana", "x".repeat(24)), room.names())
        now = 21_000; room.greet("1", "Ana")
        assertTrue(room.sweep())
        assertEquals(listOf("Ana"), room.names())
    }

    @Test fun readsRequestsAndRejectsBigOnes() {
        val r = PartyServer.read("POST /p/A%20B/add?q=dos+tres&x=%C3%B1 HTTP/1.1\r\nContent-Length: 2\r\n\r\n{}".byteInputStream())!!
        assertEquals("/p/A B/add", r.path); assertEquals("dos tres", r.query["q"]); assertEquals("ñ", r.query["x"]); assertEquals("{}", r.body); assertTrue(r.post)
        assertNull(PartyServer.read("POST / HTTP/1.1\r\nContent-Length: 99999\r\n\r\n".byteInputStream()))
        assertNull(PartyServer.read(("GET / HTTP/1.1\r\nX: " + "a".repeat(9000)).byteInputStream()))
        assertNull(PartyServer.read("PUT / HTTP/1.1\r\n\r\n".byteInputStream()))
    }

    @Test fun servesOverTheNetwork() = PartyServer { Response.text(if (it.path == "/hola") 200 else 404, "${it.query["n"]}") }.use { server ->
        val ok = URL("http://127.0.0.1:${server.port}/hola?n=5").openConnection() as HttpURLConnection
        assertEquals("5", ok.inputStream.bufferedReader().readText())
        assertEquals(404, (URL("http://127.0.0.1:${server.port}/otra").openConnection() as HttpURLConnection).responseCode)
    }

    /** Las dos apps sirven la misma página. */
    @Test fun samePageAsThePc() {
        val pc = File(System.getProperty("user.home"), "OneDrive/Documentos/MeiPlayer/src-tauri/src/party/page.html")
        org.junit.Assume.assumeTrue(pc.exists())
        assertArrayEquals(pc.readBytes(), File("src/main/assets/party/page.html").readBytes())
    }
}
