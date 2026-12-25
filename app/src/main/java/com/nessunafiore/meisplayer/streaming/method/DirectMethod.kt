package com.nessunafiore.meisplayer.streaming.method

import com.nessunafiore.meisplayer.streaming.InnerTubeClient
import com.nessunafiore.meisplayer.streaming.ResolvedStream
import com.nessunafiore.meisplayer.streaming.StreamException
import com.nessunafiore.meisplayer.streaming.StreamLog
import com.nessunafiore.meisplayer.streaming.expiryOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

/** Clientes de YouTube que no piden token. Si los bloquea por robot, descansan unos minutos. */
class DirectMethod(private val client: InnerTubeClient) : StreamMethod("directo") {
    @Volatile private var visitorData: String? = null

    override suspend fun resolve(videoId: String): ResolvedStream {
        var last: IOException = StreamException(StreamException.Kind.UNKNOWN)
        for (c in CLIENTS) {
            try { return StreamLog.timed("directo ${c.name}") { request(videoId, c) } }
            catch (e: StreamException) { last = e; if (e.kind == StreamException.Kind.UNPLAYABLE) break }
            catch (e: IOException) { last = e }
        }
        if (kindOf(last) == StreamException.Kind.BOT_CHECK) pause()
        throw last
    }

    override fun kindOf(error: Exception) = super.kindOf(error) ?: if (error is IOException) StreamException.Kind.NETWORK else null

    private suspend fun visitor(): String? {
        visitorData?.let { return it }
        return runCatching {
            client.post("browse", JSONObject().put("browseId", "FEmusic_home")).optJSONObject("responseContext")?.optString("visitorData")
        }.getOrNull()?.takeIf { it.isNotEmpty() }?.also { visitorData = it }
    }

    private suspend fun request(videoId: String, cl: PlayClient): ResolvedStream {
        val vd = visitor()
        return withContext(Dispatchers.IO) {
            val c = JSONObject().put("clientName", cl.name).put("clientVersion", cl.version).put("hl", "en").put("gl", "US")
            cl.extra.forEach { (k, v) -> c.put(k, v) }
            if (vd != null) c.put("visitorData", vd)
            val body = JSONObject().put("context", JSONObject().put("client", c)).put("videoId", videoId)
                .put("contentCheckOk", true).put("racyCheckOk", true)
            val req = Request.Builder().url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                .header("User-Agent", cl.ua).header("X-YouTube-Client-Name", cl.id).header("X-YouTube-Client-Version", cl.version)
                .apply { if (vd != null) header("X-Goog-Visitor-Id", vd) }
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            val root = client.http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) throw StreamException(StreamException.Kind.NETWORK)
                JSONObject(r.body?.string() ?: throw StreamException(StreamException.Kind.NETWORK))
            }
            val status = root.optJSONObject("playabilityStatus")?.optString("status")
            if (status == "LOGIN_REQUIRED") throw StreamException(StreamException.Kind.BOT_CHECK)
            if (status != "OK") throw StreamException(StreamException.Kind.UNPLAYABLE)
            val formats = root.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats") ?: throw StreamException(StreamException.Kind.UNPLAYABLE)
            val audio = (0 until formats.length()).map { formats.getJSONObject(it) }
                .filter { it.optString("mimeType").startsWith("audio/") && it.optString("url").isNotEmpty() && it.optString("contentLength").isNotEmpty() }
            // Se prefiere AAC en mp4 (itag 140): busca bien y lo leen todos los reproductores.
            val best = audio.filter { it.optString("mimeType").contains("mp4a") }.maxByOrNull { it.optInt("bitrate") }
                ?: audio.maxByOrNull { it.optInt("bitrate") } ?: throw StreamException(StreamException.Kind.UNPLAYABLE)
            val url = best.getString("url")
            ResolvedStream(url, expiryOf(url), best.getString("contentLength").toLong(), best.optString("mimeType").substringBefore(';'), cl.ua, cl.chunk)
        }
    }

    private companion object {
        val CLIENTS = listOf(
            PlayClient("ANDROID_VR", "1.60.19", "28", "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip", 512L * 1024,
                mapOf("deviceMake" to "Oculus", "deviceModel" to "Quest 3", "osName" to "Android", "osVersion" to "12L", "androidSdkVersion" to 32)),
            PlayClient("VISIONOS", "1.04", "101", "com.google.visionos.youtube/1.04(RealityDevice17,1; U; CPU visionOS 26_6_0 like Mac OS X; US)", 1024L * 1024,
                mapOf("clientScreen" to "WATCH", "platform" to "MOBILE", "deviceMake" to "Apple", "deviceModel" to "RealityDevice17,1", "osName" to "visionOS", "osVersion" to "26.6.0.23O770")),
        )
    }
}

private class PlayClient(val name: String, val version: String, val id: String, val ua: String, val chunk: Long, val extra: Map<String, Any>)
