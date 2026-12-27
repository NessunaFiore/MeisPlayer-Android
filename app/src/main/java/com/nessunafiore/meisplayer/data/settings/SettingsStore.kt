package com.nessunafiore.meisplayer.data.settings

import android.content.Context
import com.nessunafiore.meisplayer.core.i18n.Language
import com.nessunafiore.meisplayer.core.theme.Palettes
import com.nessunafiore.meisplayer.core.theme.ThemePalette
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Settings(
    val themeId: String = "rosa",
    val customPrimary: Int = Palettes.DEFAULT_PRIMARY,
    val customSecondary: Int = Palettes.DEFAULT_SECONDARY,
    val language: Language? = null,
    val onboarded: Boolean = false,
    val lyricsOnline: Boolean = true,
    val tintPlayer: Boolean = true,
    val sort: String = "titleAsc",
    val downloadQuality: String = "best",
    val historyEnabled: Boolean = true,
    val youtube: Boolean = true,
    val autoplay: Boolean = true,
    /** Contar lo escuchado en la cuenta de YouTube Music. Apagado: escribe en la cuenta. */
    val youtubeHistory: Boolean = false,
    /** Leer Spotify con las claves propias; si no, solo listas públicas. Null: aún no se eligió. */
    val spotifyApi: Boolean? = null,
) {
    val palette: ThemePalette
        get() = if (themeId == "custom") {
            Palettes.custom(Color(0xFF000000.toInt() or customPrimary), Color(0xFF000000.toInt() or customSecondary))
        } else Palettes.byId(themeId) ?: Palettes.Rosa
}

/** Ajustes simples en SharedPreferences, expuestos como StateFlow (equivalente a settings.ts). */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<Settings> = _state.asStateFlow()
    val value: Settings get() = _state.value

    private fun load() = Settings(
        themeId = prefs.getString("theme", "rosa") ?: "rosa",
        customPrimary = prefs.getInt("customPrimary", Palettes.DEFAULT_PRIMARY),
        customSecondary = prefs.getInt("customSecondary", Palettes.DEFAULT_SECONDARY),
        language = Language.fromCode(prefs.getString("language", null)),
        onboarded = prefs.getBoolean("onboarded", false),
        lyricsOnline = prefs.getBoolean("lyricsOnline", true),
        tintPlayer = prefs.getBoolean("tintPlayer", true),
        sort = prefs.getString("sort", "titleAsc") ?: "titleAsc",
        downloadQuality = prefs.getString("quality", "best") ?: "best",
        historyEnabled = prefs.getBoolean("history", true),
        youtube = prefs.getBoolean("youtube", true),
        autoplay = prefs.getBoolean("autoplay", true),
        youtubeHistory = prefs.getBoolean("youtubeHistory", false),
        spotifyApi = if (prefs.contains("spotifyApi")) prefs.getBoolean("spotifyApi", false) else null,
    )

    fun update(change: (Settings) -> Settings) {
        val s = change(_state.value)
        _state.value = s
        prefs.edit()
            .putString("theme", s.themeId).putInt("customPrimary", s.customPrimary)
            .putInt("customSecondary", s.customSecondary).putString("language", s.language?.code)
            .putBoolean("onboarded", s.onboarded).putBoolean("lyricsOnline", s.lyricsOnline)
            .putBoolean("tintPlayer", s.tintPlayer).putString("sort", s.sort).putString("quality", s.downloadQuality)
            .putBoolean("history", s.historyEnabled).putBoolean("youtube", s.youtube).putBoolean("autoplay", s.autoplay).putBoolean("youtubeHistory", s.youtubeHistory)
            .apply { s.spotifyApi?.let { putBoolean("spotifyApi", it) } }
            .apply()
    }

    fun getString(key: String): String? = prefs.getString(key, null)
    fun putString(key: String, value: String?) { prefs.edit().putString(key, value).apply() }
}
