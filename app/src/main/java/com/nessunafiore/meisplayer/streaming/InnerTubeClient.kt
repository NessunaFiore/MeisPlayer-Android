package com.nessunafiore.meisplayer.streaming

import com.nessunafiore.meisplayer.account.Profile
import com.nessunafiore.meisplayer.core.security.SecretVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Cliente mínimo de la API interna de YouTube Music (WEB_REMIX). La sesión, si existe, viene del Keystore. */
class InnerTubeClient(private val vault: SecretVault, val http: OkHttpClient = defaultHttp()) {

    /** Canal de marca elegido (null: el principal). Se lee del Keystore en la primera petición, nunca en el hilo de interfaz. */
    @Volatile private var page: String? = null
    @Volatile private var pageRead = false
    var pageId: String?
        @Synchronized get() {
            if (!pageRead) { page = vault.get(SecretVault.PROFILE)?.let(Profile::fromJson)?.id?.ifEmpty { null }; pageRead = true }
            return page
        }
        @Synchronized set(value) { page = value; pageRead = true }

    /** [signed] adjunta la sesión y el canal elegido, si los hay. [language]: idioma de los títulos que se muestran tal cual. */
    suspend fun post(endpoint: String, body: JSONObject, signed: Boolean = true, language: String = "en"): JSONObject = withContext(Dispatchers.IO) {
        val cookies = if (signed) vault.get(SecretVault.COOKIES) else null
        val page = if (cookies != null) pageId else null
        val context = context(language)
        if (page != null) context.put("user", JSONObject().put("onBehalfOfUser", page))
        body.put("context", context)
        val req = Request.Builder().url("$BASE/$endpoint${if ('?' in endpoint) '&' else '?'}prettyPrint=false")
            .header("User-Agent", UA).header("Origin", ORIGIN).header("Referer", "$ORIGIN/")
            .header("X-Origin", ORIGIN).header("Content-Type", "application/json")
            .apply {
                if (cookies != null) {
                    header("Cookie", Cookies.header(cookies))
                    Cookies.sapisidHash(cookies, ORIGIN)?.let { header("Authorization", it) }
                    header("X-Goog-AuthUser", "0")
                    if (page != null) header("X-Goog-PageId", page)
                }
            }
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            JSONObject(r.body?.string() ?: throw IOException("empty"))
        }
    }

    /** Canales de la cuenta; si accounts_list viene vacío se usa el selector de cuentas de la web. */
    suspend fun profiles(): List<Profile> {
        val found = runCatching { Profile.parse(post("account/accounts_list", JSONObject())) }.getOrDefault(emptyList())
        return found.ifEmpty { Profile.parse(accountSwitcher()) }
    }

    private suspend fun accountSwitcher(): JSONObject = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$ORIGIN/getAccountSwitcherEndpoint").header("User-Agent", UA)
            .apply { authHeaders(ORIGIN).forEach { (k, v) -> header(k, v) } }.build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            // La respuesta empieza con un prefijo de protección antes del JSON.
            JSONObject("{" + r.body?.string().orEmpty().substringAfter('{', "}"))
        }
    }

    /** Visita una dirección de YouTube con la sesión y el canal elegido. */
    suspend fun visit(url: okhttp3.HttpUrl) = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).header("User-Agent", UA).header("Referer", "$ORIGIN/")
            .apply { authHeaders(ORIGIN).forEach { (k, v) -> header(k, v) }; pageId?.let { header("X-Goog-PageId", it) } }.build()
        http.newCall(req).execute().use { r -> if (!r.isSuccessful) throw IOException("HTTP ${r.code}") }
    }

    fun hasSession() = vault.has(SecretVault.COOKIES)

    /** Cabeceras de sesión (Cookie + SAPISIDHASH) para el origen indicado; vacío si no hay sesión. */
    fun authHeaders(origin: String): Map<String, String> {
        val cookies = vault.get(SecretVault.COOKIES) ?: return emptyMap()
        val m = LinkedHashMap<String, String>()
        m["Cookie"] = Cookies.header(cookies)
        Cookies.sapisidHash(cookies, origin)?.let { m["Authorization"] = it }
        m["X-Goog-AuthUser"] = "0"; m["Origin"] = origin
        return m
    }

    private fun context(language: String) = JSONObject().put(
        "client",
        JSONObject().put("clientName", "WEB_REMIX").put("clientVersion", "1.20250310.01.00").put("hl", language).put("gl", "US"),
    )

    companion object {
        const val ORIGIN = "https://music.youtube.com"
        private const val BASE = "$ORIGIN/youtubei/v1"
        const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"

        fun defaultHttp(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).build()
    }
}
