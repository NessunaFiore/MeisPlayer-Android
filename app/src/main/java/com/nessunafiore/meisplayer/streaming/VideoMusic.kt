package com.nessunafiore.meisplayer.streaming

import com.nessunafiore.meisplayer.core.util.findAll
import com.nessunafiore.meisplayer.core.util.pathString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

/** Canción que YouTube reconoció dentro de un video (la sección "Música" de su descripción). */
data class DetectedSong(val title: String, val artist: String, val album: String, val cover: String?)

/** Lee esa sección sin cuenta. Funciona aunque quien resubió la canción le haya puesto otro título. */
class VideoMusic(private val http: OkHttpClient) {
    suspend fun of(videoId: String): List<DetectedSong> = withContext(Dispatchers.IO) {
        val client = JSONObject().put("clientName", "WEB").put("clientVersion", "2.20250310.01.00").put("hl", "en").put("gl", "US")
        val body = JSONObject().put("context", JSONObject().put("client", client)).put("videoId", videoId)
        val req = Request.Builder().url("https://www.youtube.com/youtubei/v1/next?prettyPrint=false")
            .header("User-Agent", InnerTubeClient.UA).header("Origin", "https://www.youtube.com")
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            parse(JSONObject(r.body?.string() ?: throw IOException("empty")))
        }
    }

    companion object {
        /** Las tarjetas sin álbum son de artistas o promociones, no de canciones. */
        fun parse(root: JSONObject): List<DetectedSong> = root.findAll("videoAttributeViewModel").mapNotNull { card ->
            val title = card.optString("title"); val artist = card.optString("subtitle"); val album = card.pathString("secondarySubtitle.content")
            if (title.isNullOrBlank() || artist.isNullOrBlank() || album.isNullOrBlank()) null
            else DetectedSong(title, artist, album, card.optJSONObject("image")?.optJSONArray("sources")?.optJSONObject(0)?.optString("url")?.ifBlank { null })
        }.distinct()
    }
}
