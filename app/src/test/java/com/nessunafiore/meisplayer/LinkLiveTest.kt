package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.link.Action
import com.nessunafiore.meisplayer.link.LinkHttp
import com.nessunafiore.meisplayer.link.LinkRejected
import com.nessunafiore.meisplayer.link.LinkSession
import com.nessunafiore.meisplayer.link.LinkTrack
import com.nessunafiore.meisplayer.link.LinkedPc
import com.nessunafiore.meisplayer.link.Message
import com.nessunafiore.meisplayer.link.Playback
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** El teléfono de verdad contra un MeisPlayer de PC abierto: MEIS_LINK=ip:puerto y MEIS_LINK_CODE=código. */
class LinkLiveTest {
    @Test fun talksToTheComputer() = runBlocking(Dispatchers.IO) {
        val address = System.getenv("MEIS_LINK"); assumeTrue(!address.isNullOrEmpty())
        val code = System.getenv("MEIS_LINK_CODE").orEmpty()
        println("LINK encontrados en la red: ${runCatching { LinkHttp.discover() }.getOrNull()}")
        val pc = LinkHttp.info(address.substringBefore(':'), address.substringAfter(':').toInt())
        assertTrue("un código malo se rechaza", runCatching { LinkedPc.pair(pc, "AAAAAAAA", "x") }.exceptionOrNull() is LinkRejected)
        val linked = LinkedPc.pair(pc, code, "Telefono de prueba")
        assertTrue("el código solo sirve una vez", runCatching { LinkedPc.pair(pc, code, "x") }.exceptionOrNull() is LinkRejected)
        val stranger = LinkSession(linked.copy(key = ByteArray(32)))
        assertTrue("sin la clave no se entra", runCatching { stranger.connect() }.exceptionOrNull() is LinkRejected)

        val session = LinkSession(linked)
        val transfer = CompletableDeferred<Message.Transfer>()
        session.connect()
        val listening = launch {
            // Al cerrar la sesión, la lectura pendiente se corta con un error.
            runCatching {
                session.listen { m ->
                    println("LINK llega: " + m.toString().take(170))
                    if (m is Message.Transfer) transfer.complete(m)
                }
            }
        }
        val song = LinkTrack("Sailor Song", listOf("Gigi Perez"), null, 211_000, null, "kJQP7kiw5Fk")
        session.send(Message.State(Playback(song, true, false, 30_000, 211_000, 0.5f)))
        session.send(Message.Upcoming(listOf(song)))
        // La música del teléfono pasa a la PC, se controla allí y vuelve.
        session.send(Message.Transfer(listOf(song, song.copy(videoId = "4NRXx6U8ABQ", title = "Otra")), 20_000, true))
        delay(9_000)
        session.send(Message.Command(Action.VOLUME, 0.3)); session.send(Message.Command(Action.SEEK, 60_000.0))
        delay(3_000)
        session.send(Message.Command(Action.NEXT)); delay(6_000)
        session.send(Message.Pull)
        val back = withTimeout(5_000) { transfer.await() }
        println("LINK vuelve: ${back.tracks.map { it.title }} en ${back.positionMs} ms, sonando=${back.playing}")
        assertTrue(back.tracks.first().title == "Otra")
        delay(12_000) // Un ping al menos.
        session.close(); listening.cancel()
    }
}
