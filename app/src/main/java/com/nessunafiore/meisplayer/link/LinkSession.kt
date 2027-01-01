package com.nessunafiore.meisplayer.link

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.Closeable
import java.io.IOException
import java.net.URLEncoder

/** Transporte común para vínculo local (LAN) y puente online (WebSocket). */
interface LinkTransport : Closeable {
    suspend fun connect()
    suspend fun listen(onMessage: suspend (Message) -> Unit)
    suspend fun send(message: Message)
}

/** Una conexión abierta con el PC: recibe por una respuesta que no termina y envía con peticiones sueltas. */
class LinkSession(private val pc: LinkedPc) : LinkTransport {
    private var stream: LinkHttp.Stream? = null
    private var sid = ""
    private var received = 0L
    private var sent = 0L
    private val turn = Mutex()
    private val challenge = LinkCrypto.encode(LinkCrypto.random(16))

    private fun url(path: String, extra: String = "") = "$path?device=${pc.device}$extra"

    /** Abre y comprueba que quien contesta es el PC vinculado, y que lo hace ahora. */
    override suspend fun connect() = withContext(Dispatchers.IO) {
        val hello = LinkCrypto.seal(pc.key, LinkCrypto.PHONE, JSONObject().put("challenge", challenge).toString())
        // El PC da señales cada 10 s; con más silencio se da por perdido. Si no está en esta red, pronto se prueba por internet.
        stream = LinkHttp.open(pc.host, pc.port, url("/meis/events", "&hello=" + URLEncoder.encode(hello, "UTF-8")), silenceMs = 25_000, connectMs = 1_500)
        read() ?: throw IOException("cerrado")
        send(Message.Ping)
    }

    /** Entrega cada mensaje hasta que se corte. */
    override suspend fun listen(onMessage: suspend (Message) -> Unit) = withContext(Dispatchers.IO) {
        while (currentCoroutineContext().isActive) {
            val o = read() ?: break
            Message.fromJson(o.getJSONObject("message"))?.let { onMessage(it) }
        }
    }

    private fun read(): JSONObject? {
        val line = stream?.next() ?: return null
        val o = LinkCrypto.openJson(pc.key, LinkCrypto.PC, line)
        val seq = o.getLong("seq")
        if (o.getString("echo") != challenge || seq <= received) throw IOException("mensaje repetido")
        received = seq
        sid = o.getString("sid")
        return o
    }

    override suspend fun send(message: Message) = withContext(Dispatchers.IO) {
        turn.withLock {
            val up = JSONObject().put("sid", sid).put("seq", ++sent).put("message", message.toJson())
            LinkHttp.request(pc.host, pc.port, url("/meis/send"), LinkCrypto.seal(pc.key, LinkCrypto.PHONE, up.toString()))
        }
        Unit
    }

    override fun close() { stream?.close() }
}
