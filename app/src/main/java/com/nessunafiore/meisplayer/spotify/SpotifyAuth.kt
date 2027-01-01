package com.nessunafiore.meisplayer.spotify

import com.nessunafiore.meisplayer.BuildConfig
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.nessunafiore.meisplayer.core.security.SecretVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

enum class SpotifyState { NO_KEYS, KEYS_SAVED, CONNECTED }

/**
 * OAuth de Spotify con tus propias claves, flujo PKCE: solo hace falta el Client ID (no hay Client Secret que guardar).
 * Client ID y tokens se guardan cifrados con el Keystore y nunca se escriben en logs.
 */
class SpotifyAuth(private val context: Context, private val vault: SecretVault, private val http: OkHttpClient) {
    private val _state = MutableStateFlow(compute())
    val state: StateFlow<SpotifyState> = _state.asStateFlow()
    private val prefs = context.getSharedPreferences("spotify_flow", Context.MODE_PRIVATE)

    private fun compute() = when {
        vault.has(SecretVault.SPOTIFY_TOKEN) -> SpotifyState.CONNECTED
        vault.has(SecretVault.SPOTIFY_CLIENT) -> SpotifyState.KEYS_SAVED
        else -> SpotifyState.NO_KEYS
    }

    fun saveClientId(id: String) { vault.put(SecretVault.SPOTIFY_CLIENT, id.trim()); _state.value = compute() }

    fun forget() { vault.remove(SecretVault.SPOTIFY_CLIENT); vault.remove(SecretVault.SPOTIFY_TOKEN); _state.value = compute() }

    /** Abre el navegador con la página de autorización. */
    fun authorize(): Boolean {
        val client = vault.get(SecretVault.SPOTIFY_CLIENT) ?: return false
        val verifier = randomString(64)
        val challenge = Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()), URL_SAFE)
        val st = randomString(16)
        prefs.edit().putString("verifier", verifier).putString("state", st).apply()
        val uri = Uri.parse("https://accounts.spotify.com/authorize").buildUpon()
            .appendQueryParameter("client_id", client).appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT).appendQueryParameter("scope", "playlist-read-private playlist-read-collaborative")
            .appendQueryParameter("code_challenge_method", "S256").appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("state", st).build()
        return runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }

    /** Llamado desde MainActivity cuando el navegador vuelve con meisplayer://spotify-callback?code=... */
    suspend fun handleCallback(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        if (uri.scheme != BuildConfig.APP_SCHEME || uri.host != "spotify-callback") return@withContext false
        val code = uri.getQueryParameter("code") ?: return@withContext false
        if (uri.getQueryParameter("state") != prefs.getString("state", null)) return@withContext false
        val verifier = prefs.getString("verifier", null) ?: return@withContext false
        val client = vault.get(SecretVault.SPOTIFY_CLIENT) ?: return@withContext false
        val ok = try { requestToken(
            FormBody.Builder().add("grant_type", "authorization_code").add("code", code).add("redirect_uri", REDIRECT)
                .add("client_id", client).add("code_verifier", verifier).build(),
        ) } catch (e: Exception) { false }
        prefs.edit().clear().apply()
        _state.value = compute()
        ok
    }

    /** Token de acceso vigente; lo renueva con el refresh token si hace falta. */
    suspend fun accessToken(): String? = withContext(Dispatchers.IO) {
        val saved = vault.get(SecretVault.SPOTIFY_TOKEN)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return@withContext null
        if (saved.optLong("expiresAt") > System.currentTimeMillis() + 30_000) return@withContext saved.getString("access")
        val client = vault.get(SecretVault.SPOTIFY_CLIENT) ?: return@withContext null
        val refresh = saved.optString("refresh").ifEmpty { return@withContext null }
        val ok = requestToken(FormBody.Builder().add("grant_type", "refresh_token").add("refresh_token", refresh).add("client_id", client).build(), refresh)
        if (!ok) { vault.remove(SecretVault.SPOTIFY_TOKEN); _state.value = compute(); return@withContext null }
        vault.get(SecretVault.SPOTIFY_TOKEN)?.let { JSONObject(it).optString("access") }
    }

    /** Falso si Spotify rechaza el permiso. Un corte de red lanza, para no olvidar una conexión que sigue valiendo. */
    private fun requestToken(body: FormBody, keepRefresh: String? = null): Boolean =
        http.newCall(Request.Builder().url("https://accounts.spotify.com/api/token").post(body).build()).execute().use { r ->
            if (r.code in 400..403) return false
            if (!r.isSuccessful) throw spotifyHttpError(r.code)
            val o = JSONObject(r.body?.string() ?: return false)
            vault.put(
                SecretVault.SPOTIFY_TOKEN,
                JSONObject().put("access", o.getString("access_token"))
                    .put("refresh", o.optString("refresh_token").ifEmpty { keepRefresh ?: "" })
                    .put("expiresAt", System.currentTimeMillis() + o.optLong("expires_in", 3600) * 1000).toString(),
            )
            true
        }

    private fun randomString(n: Int): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        val rnd = SecureRandom()
        return String(CharArray(n) { chars[rnd.nextInt(chars.length)] })
    }

    companion object {
        const val REDIRECT = BuildConfig.APP_SCHEME + "://spotify-callback"
        private const val URL_SAFE = Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
    }
}
