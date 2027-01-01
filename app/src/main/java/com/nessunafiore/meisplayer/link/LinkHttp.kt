package com.nessunafiore.meisplayer.link

import com.nessunafiore.meisplayer.BuildConfig
import org.json.JSONObject
import java.io.BufferedReader
import java.io.Closeable
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

/** Contenido del QR de la PC: MEIS:ip:puerto:código o MEIS:online:código. */
data class LinkQr(val address: String, val code: String) {
    companion object {
        private val FORMAT = Regex("MEIS:(online|\\d{1,3}(?:\\.\\d{1,3}){3}:\\d{1,5}):([A-Z2-9]{8})")
        fun parse(text: String): LinkQr? = FORMAT.matchEntire(text.trim())?.let { LinkQr(it.groupValues[1], it.groupValues[2]) }
    }
}

/** Equipo que contestó en la red. */
data class FoundPc(val id: String, val name: String, val host: String, val port: Int)

class LinkRejected : IOException("rechazado")

/**
 * HTTP/1.0 mínimo por la red local. Android no deja usar HTTP sin TLS con el cliente normal; aquí el contenido ya va
 * cifrado por [LinkCrypto], así que se habla directamente por el socket. Todas las funciones bloquean: usar en IO.
 */
object LinkHttp {
    const val PORT = 47_813 + BuildConfig.PORT_SHIFT
    private const val DISCOVERY = 47_814 + BuildConfig.PORT_SHIFT
    private const val QUESTION = "MEISPLAYER?"

    class Stream(private val socket: Socket, private val reader: BufferedReader) : Closeable {
        /** Siguiente mensaje, o null si el PC cerró. */
        fun next(): String? = reader.readLine()
        override fun close() { runCatching { socket.close() } }
    }

    fun open(host: String, port: Int, path: String, body: String? = null, silenceMs: Int = 8_000, connectMs: Int = 4_000): Stream {
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress(host, port), connectMs)
            socket.soTimeout = silenceMs
            val data = body?.toByteArray()
            val head = buildString {
                append(if (data == null) "GET" else "POST").append(' ').append(path).append(" HTTP/1.0\r\nHost: ").append(host).append("\r\n")
                if (data != null) append("Content-Length: ").append(data.size).append("\r\n")
                append("\r\n")
            }
            socket.getOutputStream().run { write(head.toByteArray() + (data ?: ByteArray(0))); flush() }
            val reader = socket.getInputStream().bufferedReader()
            val status = reader.readLine()?.split(' ')?.getOrNull(1)?.toIntOrNull() ?: throw IOException("sin respuesta")
            while (!reader.readLine().isNullOrEmpty()) Unit
            if (status == 401) throw LinkRejected()
            if (status !in 200..299) throw IOException("HTTP $status")
            return Stream(socket, reader)
        } catch (e: Exception) { runCatching { socket.close() }; throw e }
    }

    fun request(host: String, port: Int, path: String, body: String? = null): String =
        open(host, port, path, body).use { s -> generateSequence { s.next() }.joinToString("\n") }

    fun info(host: String, port: Int): FoundPc = JSONObject(request(host, port, "/meis/info")).let { o ->
        if (o.optString("app") != "meisplayer") throw IOException("no es MeisPlayer")
        FoundPc(o.getString("id"), o.getString("name"), host, port)
    }

    /** Pregunta a toda la red y espera un momento las respuestas. */
    fun discover(waitMs: Int = 1_500): List<FoundPc> = DatagramSocket().use { socket ->
        socket.broadcast = true
        val question = QUESTION.toByteArray()
        val everyone = InetAddress.getByName("255.255.255.255")
        repeat(2) { socket.send(DatagramPacket(question, question.size, everyone, DISCOVERY)) }
        val found = LinkedHashMap<String, FoundPc>()
        val until = System.currentTimeMillis() + waitMs
        while (true) {
            val left = until - System.currentTimeMillis()
            if (left <= 0) break
            socket.soTimeout = left.toInt()
            val packet = DatagramPacket(ByteArray(1024), 1024)
            try { socket.receive(packet) } catch (_: SocketTimeoutException) { break }
            runCatching {
                val o = JSONObject(String(packet.data, 0, packet.length))
                if (o.optString("app") == "meisplayer") {
                    FoundPc(o.getString("id"), o.getString("name"), packet.address.hostAddress!!, o.getInt("port")).let { found[it.id] = it }
                }
            }
        }
        found.values.toList()
    }
}
