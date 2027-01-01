package com.nessunafiore.meisplayer.link

import android.content.Context
import org.json.JSONObject

/** Lo último que llevaba la PC: al volver a abrir la app se muestra eso mientras se conecta, no lo de este teléfono. */
class LastPlayback(context: Context) {
    private val prefs = context.getSharedPreferences("link_last", Context.MODE_PRIVATE)
    private var saved = true

    fun load(): LinkState = runCatching {
        held(Playback.fromJson(JSONObject(prefs.getString("playback", null)!!)), prefs.getLong("at", 0), System.currentTimeMillis())
    }.getOrDefault(LinkState())

    fun save(state: LinkState) {
        saved = true
        prefs.edit().putString("playback", state.playback.toJson().toString()).putLong("at", state.at).apply()
    }

    fun clear() {
        if (saved) prefs.edit().clear().apply()
        saved = false
    }

    companion object {
        /** Sonando, vale una hora; en pausa, lo mismo que se recuerda con la app abierta. */
        private const val PLAYING_MS = 60 * 60_000L

        fun held(p: Playback, at: Long, now: Long): LinkState {
            val sounds = p.playing || p.loading
            if (p.track == null || now - at !in 0 until if (sounds) PLAYING_MS else Place.REMEMBER_MS) return LinkState()
            // Esa canción ya terminó: suena otra, que se sabrá al conectar.
            val over = p.playing && p.durationMs > 0 && p.positionMs + now - at >= p.durationMs
            return LinkState(playback = if (over) p.copy(playing = false, loading = true) else p, at = at, holding = true)
        }
    }
}
