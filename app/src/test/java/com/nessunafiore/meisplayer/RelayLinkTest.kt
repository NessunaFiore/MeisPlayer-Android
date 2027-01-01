package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.link.LinkCrypto
import com.nessunafiore.meisplayer.link.LinkedPc
import com.nessunafiore.meisplayer.link.RelayLinkSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test

/** El puente de verdad con una PC simulada; solo con MEIS_LIVE. */
class RelayLinkTest {
    private val pc = LinkedPc("prueba" + LinkCrypto.random(6).joinToString("") { "%02x".format(it) }, "PC", LinkCrypto.random(32), "telefono1", "", 0)

    private fun computer(): WebSocket = OkHttpClient().newWebSocket(
        Request.Builder().url("wss://meisplayer-party.raiversawada.workers.dev/link/pc-${pc.id}?role=pc").build(),
        object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                val o = JSONObject(text)
                if (o.optString("t") != "hello") return
                val echo = LinkCrypto.openJson(pc.key, LinkCrypto.PHONE, o.getString("hello")).getString("challenge")
                val down = JSONObject().put("echo", echo).put("sid", "s").put("seq", 1).put("message", JSONObject().put("type", "ping"))
                webSocket.send(JSONObject().put("t", "down").put("device", pc.device).put("body", LinkCrypto.seal(pc.key, LinkCrypto.PC, down.toString())).toString())
            }
        },
    )

    /** Recién vinculados, la PC tarda unos segundos en entrar al puente. */
    @Test fun waitsForAComputerThatArrivesLater() = runBlocking {
        assumeTrue(System.getenv("MEIS_LIVE") != null)
        val session = RelayLinkSession(pc)
        val phone = async { runCatching { session.connect() }.exceptionOrNull() }
        delay(2_500)
        val computer = computer()
        val error = phone.await()
        session.close(); computer.cancel()
        if (error != null) throw AssertionError("no conectó: $error")
    }

    @Test fun connectsToAComputerAlreadyThere() = runBlocking {
        assumeTrue(System.getenv("MEIS_LIVE") != null)
        val computer = computer()
        delay(2_000)
        val session = RelayLinkSession(pc)
        session.connect()
        session.close(); computer.cancel()
        Unit
    }

    /** Una cancelación pararía los reintentos para siempre. */
    @Test fun anAbsentComputerIsAnOrdinaryError() = runBlocking {
        assumeTrue(System.getenv("MEIS_LIVE") != null)
        val session = RelayLinkSession(pc)
        val error = runCatching { session.connect() }.exceptionOrNull()
        session.close()
        assertNotNull(error)
        assertFalse("$error", error is CancellationException)
    }
}
