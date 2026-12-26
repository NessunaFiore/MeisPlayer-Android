package com.nessunafiore.meisplayer.taste

import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.InnerTubeClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

/** Avisa a la cuenta de YouTube Music de que una canción se escuchó, para su historial y sus recomendaciones. Solo si se activó. */
class YouTubeHistory(private val scope: CoroutineScope, private val client: InnerTubeClient, private val settings: SettingsStore) {
    fun mark(track: Track) {
        val id = track.youtubeId ?: return
        if (!settings.value.youtubeHistory) return
        // Aparte y sin reintentos: un fallo aquí no debe notarse en la música.
        scope.launch(Dispatchers.IO) {
            runCatching {
                if (!client.hasSession()) return@runCatching
                address(client.post("player", JSONObject().put("videoId", id)))?.let { client.visit(it) }
            }
        }
    }

    companion object {
        private const val LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

        /** Dirección del aviso; solo se acepta si es de YouTube, porque lleva la sesión. */
        fun address(player: JSONObject): HttpUrl? {
            val base = player.optJSONObject("playbackTracking")?.optJSONObject("videostatsPlaybackUrl")?.optString("baseUrl").orEmpty()
            val url = base.toHttpUrlOrNull() ?: return null
            if (!url.isHttps || !(url.host == "youtube.com" || url.host.endsWith(".youtube.com"))) return null
            return url.newBuilder().setQueryParameter("ver", "2").setQueryParameter("c", "WEB_REMIX")
                .setQueryParameter("cpn", String(CharArray(16) { LETTERS.random() })).build()
        }
    }
}
