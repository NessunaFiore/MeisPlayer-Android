package com.nessunafiore.meisplayer.streaming

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolución con el cliente web de YouTube Music, que es la que usan las apps abiertas estables (NewPipe, Metrolist):
 * visitorData -> PO token (BotGuard en [JsEngine]) -> /player con signatureTimestamp -> descifrado de "sig" y "n" ->
 * URL final con &pot=. Con sesión iniciada se usan cookies y el identificador de cuenta como vínculo del token.
 */
class WebStreamClient(private val client: InnerTubeClient, private val js: JsEngine) {
    private class Ctx(val visitorData: String, val binding: String, val expiresAt: Long)
    private class Tok(val value: String, val expiresAt: Long)
    private val ctxs = ConcurrentHashMap<Boolean, Ctx>()
    private val tokens = ConcurrentHashMap<String, Tok>()

    fun reset() { ctxs.clear(); tokens.clear() }

    suspend fun resolve(videoId: String, auth: Boolean): ResolvedStream {
        val ctx = context(auth)
        val info = JSONObject(js.call("playerInfo"))
        val pot = token(ctx.binding)
        val root = playerRequest(videoId, ctx, info.optInt("sts"), auth)
        return build(root, pot, js.userAgent, mapOf("Origin" to InnerTubeClient.ORIGIN, "Referer" to InnerTubeClient.ORIGIN + "/"))
    }

    private suspend fun build(root: JSONObject, pot: String?, userAgent: String, headers: Map<String, String>): ResolvedStream {
        val status = root.optJSONObject("playabilityStatus")?.optString("status")
        if (status == "LOGIN_REQUIRED") throw StreamException(StreamException.Kind.BOT_CHECK)
        if (status != "OK") throw StreamException(StreamException.Kind.UNPLAYABLE)
        val formats = root.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats") ?: throw StreamException(StreamException.Kind.UNPLAYABLE)
        val audio = (0 until formats.length()).map { formats.getJSONObject(it) }
            .filter { it.optString("mimeType").startsWith("audio/") && it.optString("contentLength").isNotEmpty() }
        val best = audio.filter { it.optString("mimeType").contains("mp4a") }.maxByOrNull { it.optInt("bitrate") }
            ?: audio.maxByOrNull { it.optInt("bitrate") } ?: throw StreamException(StreamException.Kind.UNPLAYABLE)
        var url = best.optString("url")
        if (url.isEmpty()) url = decipher(best.optString("signatureCipher"))
        url = solveN(url)
        if (pot != null) url += "&pot=$pot"
        val exp = Regex("[?&]expire=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()?.times(1000) ?: (System.currentTimeMillis() + 3 * 3600_000)
        return ResolvedStream(url, exp, best.getString("contentLength").toLong(), best.optString("mimeType").substringBefore(';'), userAgent, CHUNK, headers)
    }

    private suspend fun context(auth: Boolean): Ctx {
        ctxs[auth]?.takeIf { it.expiresAt > System.currentTimeMillis() }?.let { return it }
        val root = withContext(Dispatchers.IO) { post("browse", JSONObject().put("browseId", "FEmusic_home"), null, auth) }
        val rc = root.optJSONObject("responseContext")
        val vd = rc?.optString("visitorData").orEmpty()
        if (vd.isEmpty()) throw IOException("visitorData")
        val sync = rc?.optJSONObject("mainAppWebResponseContext")?.optString("datasyncId").orEmpty().substringBefore("||")
        val c = Ctx(vd, if (auth && sync.isNotEmpty()) sync else vd, System.currentTimeMillis() + 20 * 60_000)
        ctxs[auth] = c
        return c
    }

    private suspend fun token(binding: String): String {
        tokens[binding]?.takeIf { it.expiresAt > System.currentTimeMillis() }?.let { return it.value }
        val v = js.call("mint", binding).trim('"')
        tokens[binding] = Tok(v, System.currentTimeMillis() + 30 * 60_000)
        return v
    }

    private suspend fun playerRequest(videoId: String, ctx: Ctx, sts: Int, auth: Boolean): JSONObject = withContext(Dispatchers.IO) {
        val body = JSONObject().put("videoId", videoId).put("contentCheckOk", true).put("racyCheckOk", true)
            .put("playbackContext", JSONObject().put("contentPlaybackContext", JSONObject().put("signatureTimestamp", sts)))
        post("player", body, ctx.visitorData, auth)
    }

    private fun post(endpoint: String, body: JSONObject, visitorData: String?, auth: Boolean): JSONObject {
        val c = JSONObject().put("clientName", "WEB_REMIX").put("clientVersion", CLIENT_VERSION).put("hl", "en").put("gl", "US")
        visitorData?.let { c.put("visitorData", it) }
        body.put("context", JSONObject().put("client", c))
        val ua = js.userAgent.ifEmpty { InnerTubeClient.UA }
        val rb = Request.Builder().url("${InnerTubeClient.ORIGIN}/youtubei/v1/$endpoint?prettyPrint=false")
            .header("User-Agent", ua).header("Origin", InnerTubeClient.ORIGIN).header("Referer", InnerTubeClient.ORIGIN + "/")
            .header("X-YouTube-Client-Name", "67").header("X-YouTube-Client-Version", CLIENT_VERSION)
            .apply { visitorData?.let { header("X-Goog-Visitor-Id", it) } }
            .post(body.toString().toRequestBody("application/json".toMediaType()))
        if (auth) client.authHeaders(InnerTubeClient.ORIGIN).forEach { (k, v) -> rb.header(k, v) }
        return client.http.newCall(rb.build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            JSONObject(r.body?.string() ?: throw IOException("empty"))
        }
    }

    /** signatureCipher = "s=...&sp=sig&url=..." -> URL con la firma descifrada. */
    private suspend fun decipher(cipher: String): String {
        val q = cipher.split('&').associate { p -> p.substringBefore('=') to URLDecoder.decode(p.substringAfter('=', ""), "UTF-8") }
        val url = q["url"] ?: throw StreamException(StreamException.Kind.UNPLAYABLE)
        val s = q["s"] ?: return url
        val sig = JSONObject(js.call("solve", "sig", org.json.JSONArray().put(s))).optString(s)
        if (sig.isEmpty()) throw IOException("sig")
        return "$url&${q["sp"] ?: "signature"}=${java.net.URLEncoder.encode(sig, "UTF-8")}"
    }

    /** Sustituye el parámetro n (anti-estrangulamiento) por el valor que calcula el reproductor de YouTube. */
    private suspend fun solveN(url: String): String {
        val n = Regex("[?&]n=([^&]+)").find(url)?.groupValues?.get(1)?.let { URLDecoder.decode(it, "UTF-8") } ?: return url
        val ans = JSONObject(js.call("solve", "n", org.json.JSONArray().put(n))).optString(n)
        if (ans.isEmpty() || ans.startsWith("enhanced_except")) throw IOException("n")
        return url.replace(Regex("([?&])n=[^&]+"), "$1n=" + java.net.URLEncoder.encode(ans, "UTF-8"))
    }

    companion object {
        private const val CLIENT_VERSION = "1.20250310.01.00"
        private const val CHUNK = 1024L * 1024
    }
}
