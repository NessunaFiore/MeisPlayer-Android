package com.nessunafiore.meisplayer.link

import android.content.Context
import com.nessunafiore.meisplayer.core.util.objects
import org.json.JSONArray
import org.json.JSONObject

/** Lo último que llevaba la PC: al volver a abrir la app se muestra eso mientras se conecta, no lo de este teléfono. */
class LastPlayback(context: Context) {
    private val prefs = context.getSharedPreferences("link_last", Context.MODE_PRIVATE)
    private var saved = true

    fun load(): LinkState = runCatching {
        held(Playback.fromJson(JSONObject(prefs.getString("playback", null)!!)), prefs.getLong("at", 0), System.currentTimeMillis()).let { s ->
            val next = JSONArray(prefs.getString("upcoming", null) ?: "[]").objects().map(LinkTrack::fromJson)
            if (s.holding) s.copy(upcoming = next, sounded = prefs.getLong("sounded", s.at)) else s
        }
    }.getOrDefault(LinkState())

    fun save(state: LinkState) {
        saved = true
        prefs.edit().putString("playback", state.playback.toJson().toString()).putLong("at", state.at)
            .putString("upcoming", JSONArray(state.upcoming.map { it.toJson() }).toString()).putLong("sounded", state.sounded).apply()
    }

    fun clear() {
        if (saved) prefs.edit().remove("playback").remove("at").remove("upcoming").remove("sounded").apply()
        saved = false
    }

    /** Última vez que sonó este teléfono. */
    fun here() = prefs.getLong("here", 0)
    fun saveHere(at: Long) = prefs.edit().putLong("here", at).apply()

    companion object {
        /** Sonando, vale una hora; en pausa, hasta el día siguiente. */
        private const val PLAYING_MS = 60 * 60_000L
        const val PAUSED_MS = 24 * 60 * 60_000L

        fun held(p: Playback, at: Long, now: Long): LinkState {
            if (p.track == null || now - at !in 0 until if (p.sounds) PLAYING_MS else PAUSED_MS) return LinkState()
            // Esa canción ya terminó: suena otra, que se sabrá al conectar.
            val over = p.playing && p.durationMs > 0 && p.positionMs + now - at >= p.durationMs
            return LinkState(playback = if (over) p.copy(playing = false, loading = true) else p, at = at, holding = true, sounded = at)
        }
    }
}
