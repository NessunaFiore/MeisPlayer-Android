package com.nessunafiore.meisplayer.streaming.method

import com.nessunafiore.meisplayer.BuildConfig
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.InnerTubeClient
import com.nessunafiore.meisplayer.streaming.PythonBridge
import com.nessunafiore.meisplayer.streaming.ResolvedStream
import com.nessunafiore.meisplayer.streaming.StreamException
import com.nessunafiore.meisplayer.streaming.WatchPageClient
import com.nessunafiore.meisplayer.streaming.WebStreamClient
import com.nessunafiore.meisplayer.streaming.audius.AudiusClient
import com.nessunafiore.meisplayer.streaming.expiryOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** Audius no pasa por YouTube: una petición y suena. */
class AudiusMethod(private val audius: AudiusClient) : StreamMethod("Audius") {
    override fun handles(videoId: String) = videoId.startsWith(Track.AUDIUS_PREFIX)
    override suspend fun resolve(videoId: String) = audius.resolve(videoId)
}

/** Página del video como invitado. Va primero aunque haya sesión: con la cuenta YouTube lo rechaza. */
class PageMethod(private val watch: WatchPageClient) : StreamMethod("pagina") {
    override suspend fun resolve(videoId: String) = watch.resolve(videoId)
    override fun kindOf(error: Exception) = super.kindOf(error) ?: if (error is IOException) StreamException.Kind.NETWORK else null
    override fun onRejected() = watch.drop()
}

/** Cliente web con PO token. Usa un WebView: si no responde a tiempo se deja descansar en vez de colgar cada canción. */
class WebMethod(private val web: WebStreamClient, private val client: InnerTubeClient) : StreamMethod("web") {
    /** Sin la clave web (local.properties) este respaldo no puede funcionar y se omite. */
    override fun handles(videoId: String) = super.handles(videoId) && BuildConfig.YOUTUBE_WEB_KEY.isNotEmpty()

    override suspend fun resolve(videoId: String): ResolvedStream =
        try { withTimeout(LIMIT_MS) { web.resolve(videoId, client.hasSession()) } }
        catch (e: TimeoutCancellationException) { pause(); throw IOException("sin respuesta en ${LIMIT_MS / 1000} s") }

    override fun reset() = web.reset()

    private companion object { const val LIMIT_MS = 20_000L }
}

/** Último recurso, yt-dlp: da la URL; el tamaño se averigua pidiendo el primer byte. */
class YtDlpMethod(private val python: PythonBridge, private val http: OkHttpClient) : StreamMethod("ytdlp") {
    override suspend fun resolve(videoId: String): ResolvedStream = withContext(Dispatchers.IO) {
        val url = python.streamUrl(videoId)
        val req = Request.Builder().url(url).header("Range", "bytes=0-0").header("User-Agent", AGENT).build()
        val (len, mime) = http.newCall(req).execute().use { r ->
            val total = r.header("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: throw IOException("length")
            total to (r.header("Content-Type") ?: "audio/mp4")
        }
        ResolvedStream(url, expiryOf(url), len, mime, AGENT, CHUNK)
    }

    private companion object {
        const val AGENT = "Mozilla/5.0"
        const val CHUNK = 1024L * 1024
    }
}
