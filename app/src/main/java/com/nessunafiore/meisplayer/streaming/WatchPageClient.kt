package com.nessunafiore.meisplayer.streaming

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Vía principal de streaming, la misma estrategia que usa Musify (youtube_explode): primero se abre la página del
 * video, y la petición a /player con el cliente VISIONOS reutiliza sus cookies, su visitorData y su
 * signatureTimestamp. No necesita cuenta, PO token ni descifrar la URL. Implementación propia.
 *
 * Cada página abierta da una identidad que YouTube acepta o rechaza entera (403 al bajar el audio). Por eso la que
 * funciona se conserva para las demás canciones: evita abrir una página por canción y los rechazos.
 * [load] y [save] guardan cifrada la identidad sin cuenta entre sesiones de la app.
 */
class WatchPageClient(base: OkHttpClient, private val load: () -> String? = { null }, private val save: (String?) -> Unit = {}) {
    /**
     * YouTube marca la conexión, no solo la identidad: una vez marcada, todo lo que pasa por ella pide verificar que no
     * somos un robot. Por eso estas peticiones no comparten conexión con las de la cuenta (HTTP/2 las uniría) y se
     * estrena otra tras cada bloqueo.
     */
    private val pool = ConnectionPool(2, 1, TimeUnit.MINUTES)
    private val http = base.newBuilder().connectionPool(pool).protocols(listOf(Protocol.HTTP_1_1)).build()

    private class Identity(val visitorData: String, val cookies: String, val sts: String?, val createdAt: Long) {
        fun toJson() = JSONObject().put("v", visitorData).put("c", cookies).put("s", sts).put("t", createdAt).toString()
        fun fresh() = System.currentTimeMillis() - createdAt < LIFE_MS

        companion object {
            fun fromJson(text: String) = runCatching {
                JSONObject(text).let { Identity(it.getString("v"), it.getString("c"), it.optString("s").ifEmpty { null }, it.getLong("t")) }
            }.getOrNull()
        }
    }

    private val racers = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var guest: Identity? = null
    @Volatile private var guestRead = false

    private fun known(): Identity? {
        if (!guestRead) { guest = guest ?: load()?.let(Identity::fromJson); guestRead = true }
        return guest?.takeIf { it.fresh() }
    }

    private fun keep(identity: Identity) {
        guest = identity; guestRead = true
        runCatching { save(identity.toJson()) }
    }

    /** YouTube rechazó el audio: la próxima canción estrena identidad. */
    fun drop() {
        guest = null; guestRead = true
        runCatching { save(null) }
    }

    /** Siempre como invitado: con las cookies de la cuenta, YouTube responde 400 a este cliente (medido el 24-12-2026). */
    suspend fun resolve(videoId: String): ResolvedStream = withContext(Dispatchers.IO) {
        known()?.let { identity ->
            for (attempt in 1..2) {
                try { return@withContext player(videoId, identity) }
                catch (e: StreamException) { if (e.kind == StreamException.Kind.UNPLAYABLE) throw e }
                pool.evictAll()
            }
        }
        // Cerca de la mitad de las identidades nuevas salen malas: se prueban de dos en dos y vale la primera buena.
        var blocked = false
        for (round in 1..ROUNDS) {
            val answers = Channel<Result<Pair<Identity, ResolvedStream>?>>(Channel.UNLIMITED)
            repeat(PAIR) { racers.launch { answers.trySend(runCatching { fresh(videoId) }) } }
            val errors = ArrayList<Throwable>()
            repeat(PAIR) {
                val answer = answers.receive()
                answer.getOrNull()?.let { (identity, stream) -> keep(identity); return@withContext stream }
                answer.exceptionOrNull()?.let(errors::add)
            }
            // El aviso de robot depende de la identidad, así que otra nueva puede valer; lo demás no se arregla insistiendo.
            blocked = errors.any { (it as? StreamException)?.kind == StreamException.Kind.BOT_CHECK }
            if (blocked) pool.evictAll()
            if (errors.size == PAIR && !blocked) throw errors.firstOrNull { it is StreamException } ?: errors.first()
        }
        throw StreamException(if (blocked) StreamException.Kind.BOT_CHECK else StreamException.Kind.NETWORK)
    }

    /** Una identidad mala da URL pero no deja bajar la canción entera: se comprueba antes de quedarse con ella (si no, null). */
    private fun fresh(videoId: String): Pair<Identity, ResolvedStream>? {
        val identity = open(videoId)
        val stream = player(videoId, identity)
        return if (downloadable(stream)) identity to stream else null
    }

    private fun downloadable(s: ResolvedStream): Boolean {
        val req = Request.Builder().url(s.url).header("User-Agent", s.userAgent).header("Range", "bytes=0-${minOf(s.contentLength, s.chunkBytes) - 1}").build()
        // Basta con el estado: se cierra sin leer el audio.
        return http.newCall(req).execute().use { it.isSuccessful }
    }

    private fun open(videoId: String): Identity {
        val page = Request.Builder().url("https://www.youtube.com/watch?v=$videoId&bpctr=9999999999&has_verified=1&hl=en")
            .header("User-Agent", PAGE_UA).header("Cookie", "CONSENT=YES+cb").header("Accept-Language", "en-US,en;q=0.5").build()
        val (html, cookies) = StreamLog.timed("  abrir pagina") { http.newCall(page).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            (r.body?.string() ?: throw IOException("empty")) to r.headers("set-cookie").joinToString("; ") { it.substringBefore(';') }
        } }
        val visitorData = Regex("\"visitorData\":\"([^\"]+)\"").find(html)?.groupValues?.get(1) ?: throw IOException("visitorData")
        return Identity(visitorData, cookies, Regex("\"STS\":(\\d+)").find(html)?.groupValues?.get(1), System.currentTimeMillis())
    }

    private fun player(videoId: String, identity: Identity): ResolvedStream {
        val sts = identity.sts
        val client = JSONObject().put("clientName", "VISIONOS").put("clientVersion", VERSION).put("deviceMake", "Apple")
            .put("deviceModel", "RealityDevice17,1").put("userAgent", STREAM_UA).put("osName", "visionOS").put("osVersion", "26.5.23O471")
            .put("hl", "en").put("timeZone", "UTC").put("utcOffsetMinutes", 0)
        val body = JSONObject().put("context", JSONObject().put("client", client)).put("videoId", videoId)
        if (sts != null) body.put(
            "playbackContext",
            JSONObject().put("contentPlaybackContext", JSONObject().put("html5Preference", "HTML5_PREF_WANTS").put("signatureTimestamp", sts)),
        )
        val req = Request.Builder().url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .header("User-Agent", STREAM_UA).header("X-Youtube-Client-Name", "VISIONOS").header("X-Youtube-Client-Version", VERSION)
            .header("X-Goog-Visitor-Id", identity.visitorData).header("Origin", "https://www.youtube.com").header("Sec-Fetch-Mode", "navigate")
            .header("Cookie", identity.cookies)
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        val root = StreamLog.timed("  player") { http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            JSONObject(r.body?.string() ?: throw IOException("empty"))
        } }

        val status = root.optJSONObject("playabilityStatus")?.optString("status")
        if (status == "LOGIN_REQUIRED") throw StreamException(StreamException.Kind.BOT_CHECK)
        if (status != "OK") throw StreamException(StreamException.Kind.UNPLAYABLE)
        val formats = root.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats") ?: throw StreamException(StreamException.Kind.UNPLAYABLE)
        val audio = (0 until formats.length()).map { formats.getJSONObject(it) }
            .filter { it.optString("mimeType").startsWith("audio/") && it.optString("url").isNotEmpty() && it.optString("contentLength").isNotEmpty() }
        val best = audio.filter { it.optString("mimeType").contains("mp4a") }.maxByOrNull { it.optInt("bitrate") }
            ?: audio.maxByOrNull { it.optInt("bitrate") } ?: throw StreamException(StreamException.Kind.UNPLAYABLE)
        val url = best.getString("url")
        val expires = Regex("[?&]expire=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()?.times(1000)
            ?: (System.currentTimeMillis() + 3 * 3600_000)
        return ResolvedStream(url, expires, best.getString("contentLength").toLong(), best.optString("mimeType").substringBefore(';'), STREAM_UA, CHUNK)
    }

    companion object {
        private const val ROUNDS = 3
        private const val PAIR = 2
        private const val LIFE_MS = 12 * 3600_000L
        private const val VERSION = "1.02"
        private const val PAGE_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/149.0.7827.232 Safari/537.36"
        private const val STREAM_UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"
        // Una sola petición por pista: al pedir por bloques, googlevideo devolvía 403 a partir del primer MB en algunas.
        private const val CHUNK = 10L * 1024 * 1024
    }
}
