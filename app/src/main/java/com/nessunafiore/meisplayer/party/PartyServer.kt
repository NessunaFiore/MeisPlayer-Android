package com.nessunafiore.meisplayer.party

import java.io.BufferedInputStream
import java.io.Closeable
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

class Request(val post: Boolean, val path: String, val query: Map<String, String>, val body: String)

class Response(val status: Int, val type: String = "text/plain; charset=utf-8", val body: ByteArray = ByteArray(0), val headers: Map<String, String> = emptyMap()) {
    companion object {
        val GONE = Response(404)
        fun text(status: Int, text: String) = Response(status, body = text.toByteArray())
        fun json(text: String) = Response(200, "application/json; charset=utf-8", text.toByteArray())
    }
}

/** Servidor HTTP pequeño para la red local: una respuesta por conexión, con límites de tamaño, tiempo y conexiones. */
class PartyServer(private val answer: (Request) -> Response) : Closeable {
    private val socket = ServerSocket().apply {
        reuseAddress = true
        try { bind(InetSocketAddress(PORT)) } catch (_: java.net.BindException) { bind(InetSocketAddress(0)) }
    }
    val port: Int get() = socket.localPort
    private val pool = ThreadPoolExecutor(THREADS, THREADS, 10, TimeUnit.SECONDS, ArrayBlockingQueue(64)).apply { allowCoreThreadTimeOut(true) }

    init {
        Thread({
            while (!socket.isClosed) {
                val guest = runCatching { socket.accept() }.getOrNull() ?: continue
                runCatching { pool.execute { serve(guest) } }.onFailure { runCatching { guest.close() } }
            }
        }, "party").apply { isDaemon = true }.start()
    }

    private fun serve(guest: Socket) {
        guest.use {
            runCatching {
                it.soTimeout = 5_000
                val request = read(BufferedInputStream(it.getInputStream())) ?: return
                val response = runCatching { answer(request) }.getOrElse { Response(500) }
                val head = buildString {
                    append("HTTP/1.1 ").append(response.status).append(" -\r\nContent-Type: ").append(response.type)
                    append("\r\nContent-Length: ").append(response.body.size).append("\r\nConnection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\n")
                    response.headers.forEach { (k, v) -> append(k).append(": ").append(v).append("\r\n") }
                    append("\r\n")
                }
                it.getOutputStream().run { write(head.toByteArray() + response.body); flush() }
            }
        }
    }

    override fun close() { runCatching { socket.close() }; pool.shutdownNow() }

    companion object {
        const val PORT = 47_820
        private const val THREADS = 8
        private const val HEAD = 8_192
        private const val BODY = 4_096

        private fun line(input: InputStream, left: IntArray): String? {
            val out = StringBuilder()
            while (true) {
                val c = input.read()
                if (c < 0 || --left[0] < 0) return null
                if (c == '\n'.code) return out.toString().trimEnd('\r')
                out.append(c.toChar())
            }
        }

        /** Null si la petición no es válida o es demasiado grande. */
        fun read(input: InputStream): Request? {
            val left = intArrayOf(HEAD)
            val (method, target) = line(input, left)?.split(' ')?.takeIf { it.size == 3 } ?: return null
            if (method != "GET" && method != "POST") return null
            var length = 0
            while (true) {
                val header = line(input, left) ?: return null
                if (header.isEmpty()) break
                if (header.startsWith("content-length:", true)) length = header.substringAfter(':').trim().toIntOrNull()?.takeIf { it in 0..BODY } ?: return null
            }
            val body = ByteArray(length)
            var read = 0
            while (read < length) { val n = input.read(body, read, length - read); if (n < 0) return null; read += n }
            fun decode(s: String) = runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault("")
            val query = target.substringAfter('?', "").split('&').filter { '=' in it }.associate { decode(it.substringBefore('=')) to decode(it.substringAfter('=')) }
            // En la ruta, un "+" es un "+": no significa espacio como en la consulta.
            return Request(method == "POST", decode(target.substringBefore('?').replace("+", "%2B")), query, String(body))
        }
    }
}
