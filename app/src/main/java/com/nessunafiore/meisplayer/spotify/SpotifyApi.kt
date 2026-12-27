package com.nessunafiore.meisplayer.spotify

import com.nessunafiore.meisplayer.core.util.objects
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

data class SpotifyPlaylist(val id: String, val name: String, val total: Int, val cover: String?)
data class SpotifyTrack(val title: String, val artist: String, val durationMs: Long)

class SpotifyApi(private val auth: SpotifyAuth, private val http: OkHttpClient) {

    private suspend fun get(url: String): JSONObject = withContext(Dispatchers.IO) {
        val token = auth.accessToken() ?: throw SpotifyException(SpotifyProblem.AUTH)
        http.newCall(Request.Builder().url(url).header("Authorization", "Bearer $token").build()).execute().use { r ->
            if (!r.isSuccessful) throw spotifyHttpError(r.code)
            JSONObject(r.body?.string() ?: throw IOException("empty"))
        }
    }

    suspend fun playlists(): List<SpotifyPlaylist> {
        val out = ArrayList<SpotifyPlaylist>()
        var url: String? = "https://api.spotify.com/v1/me/playlists?limit=50"
        while (url != null) {
            val o = get(url)
            for (p in o.optJSONArray("items")?.objects().orEmpty()) {
                val total = p.optJSONObject("items")?.optInt("total") ?: p.optJSONObject("tracks")?.optInt("total") ?: 0
                out.add(SpotifyPlaylist(p.getString("id"), p.optString("name"), total, p.optJSONArray("images")?.objects()?.firstOrNull()?.optString("url")))
            }
            url = o.optString("next").takeIf { it.isNotEmpty() && it != "null" }
        }
        return out
    }

    /** Pide /items (nombre actual del endpoint) y, si falla, /tracks. Acepta los campos "item" y "track". */
    suspend fun tracks(id: String): List<SpotifyTrack> {
        val first = "https://api.spotify.com/v1/playlists/$id/items?limit=100"
        val legacy = "https://api.spotify.com/v1/playlists/$id/tracks?limit=100"
        var url: String? = first
        val out = ArrayList<SpotifyTrack>()
        var triedLegacy = false
        while (url != null) {
            val o = try { get(url) } catch (e: IOException) {
                if (triedLegacy || out.isNotEmpty()) throw e
                triedLegacy = true; url = legacy; continue
            }
            o.optJSONArray("items")?.objects().orEmpty().mapNotNullTo(out, ::track)
            url = o.optString("next").takeIf { it.isNotEmpty() && it != "null" }
        }
        return out
    }

    companion object {
        /**
         * Una fila de la lista, o null si es un archivo local. Solo el primer artista, como en los enlaces públicos:
         * así los dos modos buscan lo mismo y encuentran la misma versión.
         */
        fun track(row: JSONObject): SpotifyTrack? {
            val t = row.optJSONObject("item") ?: row.optJSONObject("track") ?: return null
            if (t.optBoolean("is_local")) return null
            val artist = t.optJSONArray("artists")?.objects()?.firstOrNull()?.optString("name").orEmpty()
            return SpotifyTrack(t.optString("name"), artist, t.optLong("duration_ms"))
        }
    }
}
