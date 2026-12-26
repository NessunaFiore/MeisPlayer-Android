package com.nessunafiore.meisplayer.online

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** La sala no existe, terminó o está llena: no hay que volver. */
class RoomOver(val full: Boolean = false) : Exception()

/** Conexión con el servidor de salas. */
class RoomSocket private constructor() : WebSocketListener() {
    private val opened = CompletableDeferred<Unit>()
    private lateinit var socket: WebSocket
    /** Se cierra con [RoomOver] si la party terminó, o con otro error si solo se cortó. */
    val messages = Channel<JSONObject>(Channel.UNLIMITED)

    fun say(o: JSONObject) { if (!socket.send(o.toString())) throw IOException("sala cerrada") }
    fun close() { socket.cancel(); messages.close() }

    private fun end(cause: Exception) { opened.completeExceptionally(cause); messages.close(cause) }

    override fun onOpen(webSocket: WebSocket, response: Response) { opened.complete(Unit) }
    override fun onMessage(webSocket: WebSocket, text: String) { runCatching { JSONObject(text) }.getOrNull()?.let(messages::trySend) }
    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        webSocket.close(1000, null)
        end(if (code == 4000 || code == 4004 || code == 4009) RoomOver(code == 4009) else IOException("cierre $code"))
    }
    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = end(if (response?.code == 404) RoomOver() else IOException(t))

    companion object {
        const val SERVER = "https://meisplayer-party.raiversawada.workers.dev"

        fun client(http: OkHttpClient) = http.newBuilder().pingInterval(30, TimeUnit.SECONDS).build()

        /** Código de la sala y clave del anfitrión. */
        suspend fun create(http: OkHttpClient): Pair<String, String> = withContext(Dispatchers.IO) {
            http.newCall(Request.Builder().url("$SERVER/rooms").post(ByteArray(0).toRequestBody()).build()).execute().use {
                if (!it.isSuccessful) throw IOException("sala ${it.code}")
                JSONObject(it.body!!.string()).run { getString("code") to getString("hostKey") }
            }
        }

        suspend fun open(http: OkHttpClient, code: String, join: JSONObject): RoomSocket {
            val s = RoomSocket()
            s.socket = http.newWebSocket(Request.Builder().url("$SERVER/rooms/$code").build(), s)
            try { s.opened.await(); s.say(join) } catch (e: Exception) { s.close(); throw e }
            return s
        }
    }
}
