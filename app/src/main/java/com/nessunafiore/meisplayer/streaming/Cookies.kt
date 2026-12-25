package com.nessunafiore.meisplayer.streaming

import java.security.MessageDigest

/** Cookies en formato Netscape (cookies.txt). Nunca se imprimen ni se registran. */
object Cookies {
    private val domains = listOf("youtube.com", "google.com")

    fun isValid(text: String) = parse(text).containsKey("SAPISID") || parse(text).containsKey("__Secure-3PAPISID")

    fun parse(text: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (raw in text.lineSequence()) {
            val line = raw.removePrefix("#HttpOnly_")
            if (line.isBlank() || line.startsWith("#")) continue
            val f = line.split('\t')
            if (f.size < 7 || domains.none { f[0].contains(it) }) continue
            out[f[5]] = f[6].trim()
        }
        return out
    }

    fun header(text: String): String = parse(text).entries.joinToString("; ") { "${it.key}=${it.value}" }

    /** Cabecera SAPISIDHASH que usa la web de YouTube Music. */
    fun sapisidHash(text: String, origin: String, nowSec: Long = System.currentTimeMillis() / 1000): String? {
        val c = parse(text)
        val sid = c["SAPISID"] ?: c["__Secure-3PAPISID"] ?: return null
        val digest = MessageDigest.getInstance("SHA-1").digest("$nowSec $sid $origin".toByteArray())
        return "SAPISIDHASH ${nowSec}_${digest.joinToString("") { "%02x".format(it) }}"
    }
}
