package com.nessunafiore.meisplayer.data.settings

import android.content.Context
import com.nessunafiore.meisplayer.core.i18n.Language
import com.nessunafiore.meisplayer.core.theme.Palettes
import com.nessunafiore.meisplayer.core.theme.ThemePalette
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Temas personalizados: cambian la app entera y solo reproducen lo que hay en el teléfono. */
enum class Skin(val key: String) {
    NONE(""), CASSETTE("cassette"), MP3("mp3");

    companion object { fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: NONE }
}

data class Settings(
    val themeId: String = "rosa",
    val customPrimary: Int = Palettes.DEFAULT_PRIMARY,
    val customSecondary: Int = Palettes.DEFAULT_SECONDARY,
    val language: Language? = null,
    val onboarded: Boolean = false,
    val lyricsOnline: Boolean = true,
    val sort: String = "titleAsc",
    val downloadQuality: String = "best",
    val historyEnabled: Boolean = true,
    /** Contar lo escuchado en la cuenta de YouTube Music. Apagado: escribe en la cuenta. */
    val youtubeHistory: Boolean = true,
    /** Leer Spotify con las claves propias; si no, solo listas públicas. Null: aún no se eligió. */
    val spotifyApi: Boolean? = null,
    /** Carpetas excluidas de la biblioteca local. */
    val excludedFolders: Set<String> = emptySet(),
    val skin: Skin = Skin.NONE,
    /** Color y clic de la rueda del tema MP3. */
    val mp3Color: String = "silver",
    val mp3Click: Boolean = true,
    /** Pestañas del menú: su orden, vacío si es el de siempre, y las ocultas. */
    val navOrder: List<String> = emptyList(),
    val navHidden: Set<String> = emptySet(),
    /** La biblioteca en cuadrícula; si no, en lista. */
    val libraryGrid: Boolean = true,
) {
    /** Los temas personalizados no usan internet, salvo para la letra. */
    val offline get() = skin != Skin.NONE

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
        sort = prefs.getString("sort", "titleAsc") ?: "titleAsc",
        downloadQuality = prefs.getString("quality", "best") ?: "best",
        historyEnabled = prefs.getBoolean("history", true),
        youtubeHistory = prefs.getBoolean("youtubeHistory", true),
        spotifyApi = if (prefs.contains("spotifyApi")) prefs.getBoolean("spotifyApi", false) else null,
        excludedFolders = prefs.getStringSet("excludedFolders", emptySet())?.toSet() ?: emptySet(),
        skin = Skin.fromKey(prefs.getString("skin", null)),
        mp3Color = prefs.getString("mp3Color", "silver") ?: "silver",
        mp3Click = prefs.getBoolean("mp3Click", true),
        navOrder = prefs.getString("navOrder", null)?.split(',')?.filter { it.isNotEmpty() } ?: emptyList(),
        navHidden = prefs.getStringSet("navHidden", emptySet())?.toSet() ?: emptySet(),
        libraryGrid = prefs.getBoolean("libraryGrid", true),
    )

    fun update(change: (Settings) -> Settings) {
        val s = change(_state.value)
        _state.value = s
        prefs.edit()
            .putString("theme", s.themeId).putInt("customPrimary", s.customPrimary)
            .putInt("customSecondary", s.customSecondary).putString("language", s.language?.code)
            .putBoolean("onboarded", s.onboarded).putBoolean("lyricsOnline", s.lyricsOnline)
            .putString("sort", s.sort).putString("quality", s.downloadQuality)
            .putBoolean("history", s.historyEnabled).putBoolean("youtubeHistory", s.youtubeHistory)
            .apply { s.spotifyApi?.let { putBoolean("spotifyApi", it) } }
            .putStringSet("excludedFolders", s.excludedFolders)
            .putString("skin", s.skin.key).putString("mp3Color", s.mp3Color).putBoolean("mp3Click", s.mp3Click)
            .putString("navOrder", s.navOrder.joinToString(",")).putStringSet("navHidden", s.navHidden)
            .putBoolean("libraryGrid", s.libraryGrid)
            .apply()
    }

    fun getString(key: String): String? = prefs.getString(key, null)
    fun putString(key: String, value: String?) { prefs.edit().putString(key, value).apply() }
}
