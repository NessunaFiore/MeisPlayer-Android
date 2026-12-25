package com.nessunafiore.meisplayer.lyrics

import android.content.Context
import com.nessunafiore.meisplayer.core.util.normalize
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import kotlin.math.abs

/** Orden de búsqueda: caché local (letras guardadas o importadas) -> LRCLIB (si el ajuste lo permite). */
class LyricsRepository(private val context: Context, private val http: OkHttpClient, private val settings: SettingsStore) {
    private val dir = File(context.filesDir, "lyrics").apply { mkdirs() }

    private fun key(t: Track) = normalize("${t.title} ${t.artist}").replace(' ', '_').take(120).ifEmpty { "x" }
    private fun file(t: Track) = File(dir, key(t) + ".lrc")

    suspend fun load(t: Track): Lyrics? = withContext(Dispatchers.IO) {
        file(t).takeIf { it.exists() }?.let { return@withContext Lrc.parse(it.readText()) }
        if (!settings.value.lyricsOnline) return@withContext null
        searchOnline(t)
    }

    /** Busca en internet aunque el ajuste automático esté apagado (botón manual). */
    suspend fun searchOnline(t: Track): Lyrics? = withContext(Dispatchers.IO) {
        val text = runCatching { fetch(t) }.getOrNull() ?: return@withContext null
        file(t).writeText(text)
        Lrc.parse(text)
    }

    /** Texto LRC o plano de LRCLIB, para guardarlo también en la canción descargada. */
    suspend fun textFor(t: Track): String? = withContext(Dispatchers.IO) {
        file(t).takeIf { it.exists() }?.readText() ?: runCatching { fetch(t) }.getOrNull()?.also { file(t).writeText(it) }
    }

    fun importText(t: Track, text: String): Lyrics { file(t).writeText(text); return Lrc.parse(text) }

    /** Elige la versión sincronizada cuya duración más se parece a la de la pista; así no se descuadra con remasters o versiones largas. */
    private fun fetch(t: Track): String? {
        val q = "track_name=${enc(t.title)}&artist_name=${enc(t.artist)}" + if (t.durationMs > 0) "&duration=${t.durationMs / 1000}" else ""
        val arr = get("https://lrclib.net/api/search?$q")?.let { runCatching { JSONArray(it) }.getOrNull() }
        val cands = arr?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
        fun diff(o: JSONObject) = if (t.durationMs > 0) abs(o.optDouble("duration") * 1000 - t.durationMs) else 0.0
        val synced = cands.filter { it.optString("syncedLyrics").let { s -> s.isNotBlank() && s != "null" } }
            .filter { t.durationMs <= 0 || diff(it) < 4000 }.minByOrNull(::diff)
        synced?.let { return it.optString("syncedLyrics") }
        get("https://lrclib.net/api/get?$q")?.let { o -> pick(JSONObject(o))?.let { return it } }
        return cands.firstNotNullOfOrNull { c -> c.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" } }
    }

    private fun pick(o: JSONObject): String? =
        o.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" } ?: o.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }

    private fun get(url: String): String? =
        http.newCall(Request.Builder().url(url).header("User-Agent", "MeisPlayer-Android/2.0").build()).execute().use { r ->
            if (r.isSuccessful) r.body?.string() else null
        }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    // Desfase de sincronía por canción, en milisegundos.
    fun offsetOf(t: Track): Long = context.getSharedPreferences("lyric_offsets", Context.MODE_PRIVATE).getLong(key(t), 0)
    fun saveOffset(t: Track, ms: Long) { context.getSharedPreferences("lyric_offsets", Context.MODE_PRIVATE).edit().putLong(key(t), ms).apply() }
}
