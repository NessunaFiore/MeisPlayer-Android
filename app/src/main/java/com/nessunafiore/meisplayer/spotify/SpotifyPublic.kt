package com.nessunafiore.meisplayer.spotify

import com.nessunafiore.meisplayer.core.util.objects
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** Lo que muestra un enlace público de Spotify. */
data class SpotifyLink(val name: String, val tracks: List<SpotifyTrack>)

/** Modo sin claves: la página incrustable de Spotify trae los datos en JSON. Mismas reglas que spotify/public.rs. */
class SpotifyPublic(private val http: OkHttpClient) {
    suspend fun read(link: String): SpotifyLink = withContext(Dispatchers.IO) {
        val (kind, id) = parse(link) ?: throw SpotifyException(SpotifyProblem.LINK)
        val request = Request.Builder().url("https://open.spotify.com/embed/$kind/$id").header("User-Agent", AGENT).header("Accept-Language", "es,en;q=0.8").build()
        http.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw spotifyHttpError(r.code)
            page(r.body?.string().orEmpty(), kind)
        }
    }

    companion object {
        /** Lo máximo que entrega la página pública. */
        const val LIMIT = 100
        private const val AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"
        private val LINK = Regex("(?:open\\.spotify\\.com/(?:intl-[a-z-]+/)?|spotify:)(playlist|album|track)[/:]([A-Za-z0-9]{10,40})", RegexOption.IGNORE_CASE)

        /** Tipo e id del enlace. */
        fun parse(link: String): Pair<String, String>? = LINK.find(link.trim())?.let { it.groupValues[1].lowercase() to it.groupValues[2] }

        /** Identidad de una lista en la biblioteca, venga por enlace o de la cuenta. */
        fun listId(id: String) = "spotify:$id"

        /** La identidad si el enlace es de una lista; un álbum o una canción no la tienen. */
        fun listOf(link: String): String? = parse(link)?.takeIf { it.first == "playlist" }?.let { listId(it.second) }

        private fun text(o: JSONObject, key: String) = o.optString(key).replace('\u00a0', ' ').trim()

        fun page(html: String, kind: String): SpotifyLink {
            val json = html.substringAfter("id=\"__NEXT_DATA__\"", "").substringAfter('>', "").substringBefore("</script>")
            val entity = runCatching {
                JSONObject(json).getJSONObject("props").getJSONObject("pageProps").getJSONObject("state").getJSONObject("data").getJSONObject("entity")
            }.getOrElse { throw SpotifyException(SpotifyProblem.PRIVATE) }
            val rows = if (kind == "track") {
                listOf(SpotifyTrack(text(entity, "name"), entity.optJSONArray("artists")?.objects()?.firstOrNull()?.let { text(it, "name") }.orEmpty(), entity.optLong("duration")))
            } else entity.optJSONArray("trackList")?.objects().orEmpty().map { SpotifyTrack(text(it, "title"), text(it, "subtitle").substringBefore(", "), it.optLong("duration")) }
            val tracks = rows.filter { it.title.isNotEmpty() }
            if (tracks.isEmpty()) throw SpotifyException(SpotifyProblem.PRIVATE)
            return SpotifyLink(text(entity, "name"), tracks)
        }
    }
}
