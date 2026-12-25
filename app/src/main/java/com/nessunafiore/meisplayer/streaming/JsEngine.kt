package com.nessunafiore.meisplayer.streaming

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import com.nessunafiore.meisplayer.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * WebView oculto que ejecuta assets/yt/engine.js: solver de desafíos n/sig y generación del PO token (BotGuard).
 * El WebView no tiene red propia (blockNetworkLoads): todo pasa por [Bridge.http] con OkHttp y el mismo User-Agent
 * del WebView, que es el que BotGuard espera ver. Los tokens nunca se registran.
 */
class JsEngine(private val context: Context, private val http: OkHttpClient) {
    private val main = Handler(Looper.getMainLooper())
    private val pending = ConcurrentHashMap<Int, CompletableDeferred<String>>()
    private val ids = AtomicInteger()
    private val lock = Mutex()
    private var web: WebView? = null
    private var ready: CompletableDeferred<Unit>? = null
    @Volatile var userAgent: String = ""
        private set

    suspend fun call(fn: String, vararg args: Any?, timeoutMs: Long = 90_000): String = withTimeout(timeoutMs) {
        ensure()
        val id = ids.incrementAndGet()
        val done = CompletableDeferred<String>().also { pending[id] = it }
        val json = JSONArray().apply { args.forEach { put(it) } }.toString()
        main.post { web?.evaluateJavascript("callAsync($id,${JSONObject.quote(fn)},${JSONObject.quote(json)})", null) }
        try { done.await() } finally { pending.remove(id) }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun ensure() {
        lock.withLock {
            val r = ready
            if (r != null && web != null) { r.await(); return }
            val d = CompletableDeferred<Unit>().also { ready = it }
            val html = context.assets.open("yt/solver.js").bufferedReader().use { it.readText() }.let { s ->
                "<html><head><script>window.WEB_KEY=" + JSONObject.quote(BuildConfig.YOUTUBE_WEB_KEY) + ";\n" + s + "\n" + context.assets.open("yt/engine.js").bufferedReader().use { it.readText() } + "</script></head><body></body></html>"
            }
            main.post {
                val w = WebView(context)
                w.settings.javaScriptEnabled = true
                w.settings.blockNetworkLoads = true
                w.settings.allowFileAccess = false
                userAgent = w.settings.userAgentString
                w.addJavascriptInterface(Bridge(), "Bridge")
                w.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) { d.complete(Unit) }
                    override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                        web = null; pending.values.forEach { it.completeExceptionally(IOException("WebView")) }; return true
                    }
                }
                web = w
                w.loadDataWithBaseURL("https://www.youtube.com/", html, "text/html", "utf-8", null)
            }
            d.await()
        }
    }

    fun release() { main.post { web?.destroy(); web = null; ready = null } }

    private inner class Bridge {
        @JavascriptInterface
        fun done(id: Int, ok: Boolean, payload: String) {
            val d = pending[id] ?: return
            if (ok) d.complete(payload) else d.completeExceptionally(IOException(payload))
        }

        @JavascriptInterface
        fun http(method: String, url: String, headersJson: String, body: String): String {
            val out = JSONObject()
            try {
                val req = Request.Builder().url(url).header("User-Agent", userAgent)
                val h = JSONObject(headersJson)
                h.keys().forEach { k -> req.header(k, h.getString(k)) }
                if (url.contains("youtube.com/api/jnn")) req.header("Origin", "https://www.youtube.com").header("Referer", "https://www.youtube.com/")
                if (method == "POST") req.post(body.toRequestBody((h.optString("content-type").ifEmpty { "application/json" }).toMediaTypeOrNull()))
                this@JsEngine.http.newCall(req.build()).execute().use { r -> out.put("status", r.code).put("body", r.body?.string() ?: "") }
            } catch (e: IOException) { out.put("status", 599).put("body", "") }
            return out.toString()
        }
    }
}
