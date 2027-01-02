package com.nessunafiore.meisplayer.link

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private val RELAY_BASE = com.nessunafiore.meisplayer.BuildConfig.SERVER.replaceFirst("http", "ws")

private val relayClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(45, TimeUnit.SECONDS)
        .build()
}

/** El PC da señales cada 10 s; con más silencio se da por perdido. */
private const val SILENCE_MS = 30_000L

/** Agotar la espera es un fallo corriente: como cancelación pararía los reintentos. */
private suspend fun <T : Any> within(ms: Long, block: suspend () -> T): T =
    withTimeoutOrNull(ms) { block() } ?: throw IOException("sin respuesta")

/** Empareja con la PC por el puente online (canal opaco derivado del código + ECDH P-256 efímero + LinkCrypto). */
object LinkRelay {
    suspend fun pair(code: String, phone: String): LinkedPc = withContext(Dispatchers.IO) {
        val clean = code.uppercase().filter(Char::isLetterOrDigit)
        if (clean.length != 8) throw LinkRejected()
        val channel = LinkCrypto.pairChannelId(clean)
        val device = LinkCrypto.random(12).joinToString("") { "%02x".format(it) }
        val salt = LinkCrypto.random(16)
        val ecdh = LinkCrypto.EcdhPair()

        val peerPub = CompletableDeferred<String>()
        val result = CompletableDeferred<String>()
        var socket: WebSocket? = null
        val request = Request.Builder().url("$RELAY_BASE/link/pair-$channel?role=phone").build()
        socket = relayClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    webSocket.send(JSONObject().put("t", "ecdh").put("pub", ecdh.publicB64()).toString())
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val o = runCatching { JSONObject(text) }.getOrNull() ?: return
                    when (o.optString("t")) {
                        "ecdh" -> peerPub.complete(o.getString("pub"))
                        "paired" -> result.complete(o.getString("body"))
                        "err", "pairErr" -> {
                            peerPub.completeExceptionally(LinkRejected())
                            result.completeExceptionally(LinkRejected())
                        }
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    peerPub.completeExceptionally(t)
                    result.completeExceptionally(t)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (!peerPub.isCompleted) peerPub.completeExceptionally(IOException("cerrado"))
                    if (!result.isCompleted) result.completeExceptionally(IOException("cerrado"))
                }
            },
        )
        try {
            val shared = within(10_000) { ecdh.agree(peerPub.await()) }
            val temporary = LinkCrypto.fromCode(clean, salt + shared)
            val body = JSONObject()
                .put("device", device)
                .put("salt", LinkCrypto.encode(salt))
                .put("box", LinkCrypto.seal(temporary, LinkCrypto.PHONE, JSONObject().put("name", phone).toString()))
            val envelope = JSONObject().put("t", "pair").put("body", body).toString()
            if (socket?.send(envelope) != true) throw IOException("envío fallido")
            val sealed = within(12_000) { result.await() }
            val answer = LinkCrypto.openJson(temporary, LinkCrypto.PC, sealed)
            LinkedPc(answer.getString("id"), answer.getString("name"), LinkCrypto.decode(answer.getString("key")), device, "", 0)
        } finally {
            runCatching { socket?.close(1000, "done") }
        }
    }
}

/** Sesión cifrada extremo a extremo sobre el puente online (WebSocket WSS). */
class RelayLinkSession(private val pc: LinkedPc) : LinkTransport {
    private var socket: WebSocket? = null
    private val incoming = Channel<String>(Channel.UNLIMITED)
    private var sid = ""
    private var received = 0L
    private var sent = 0L
    private val turn = Mutex()
    private val challenge = LinkCrypto.encode(LinkCrypto.random(16))

    override suspend fun connect() = withContext(Dispatchers.IO) {
        val hello = LinkCrypto.seal(pc.key, LinkCrypto.PHONE, JSONObject().put("challenge", challenge).toString())
        val req = Request.Builder().url("$RELAY_BASE/link/pc-${pc.id}?role=phone&device=${pc.device}").build()
        socket = relayClient.newWebSocket(
            req,
            object : WebSocketListener() {
                private var greeted = false

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val o = runCatching { JSONObject(text) }.getOrNull() ?: return
                    when (o.optString("t")) {
                        "down" -> incoming.trySend(o.getString("body"))
                        "err" -> incoming.close(LinkRejected())
                    }
                    if (o.optString("relay") != "peer") return
                    // El puente avisa cuando la PC está: antes, el saludo se perdería.
                    if (o.optBoolean("online") && !greeted) {
                        greeted = true
                        webSocket.send(JSONObject().put("t", "hello").put("device", pc.device).put("hello", hello).toString())
                    } else {
                        // Se fue, o volvió a entrar y ya no conoce esta conexión.
                        incoming.close(IOException("pc desconectada"))
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    incoming.close(t)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    incoming.close()
                }
            },
        )
        within(10_000) { read() ?: throw IOException("cerrado") }
        send(Message.Ping)
    }

    override suspend fun listen(onMessage: suspend (Message) -> Unit) = withContext(Dispatchers.IO) {
        while (true) {
            val o = withTimeoutOrNull(SILENCE_MS) { read() } ?: break
            Message.fromJson(o.getJSONObject("message"))?.let { onMessage(it) }
        }
    }

    private suspend fun read(): JSONObject? {
        val line = incoming.receiveCatching().getOrNull() ?: return null
        val o = LinkCrypto.openJson(pc.key, LinkCrypto.PC, line)
        val seq = o.getLong("seq")
        if (o.getString("echo") != challenge || seq <= received) throw IOException("mensaje repetido")
        received = seq
        sid = o.getString("sid")
        return o
    }

    override suspend fun send(message: Message) = withContext(Dispatchers.IO) {
        turn.withLock {
            val ws = socket ?: throw IOException("sin conexión")
            val up = JSONObject().put("sid", sid).put("seq", ++sent).put("message", message.toJson())
            val body = LinkCrypto.seal(pc.key, LinkCrypto.PHONE, up.toString())
            val envelope = JSONObject().put("t", "up").put("device", pc.device).put("body", body).toString()
            if (!ws.send(envelope)) throw IOException("envío fallido")
        }
    }

    override fun close() {
        incoming.close()
        runCatching { socket?.close(1000, "closed") }
        socket = null
    }
}
