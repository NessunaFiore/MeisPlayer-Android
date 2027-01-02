package com.nessunafiore.meisplayer.sync

import com.nessunafiore.meisplayer.core.i18n.Language
import com.nessunafiore.meisplayer.core.theme.Palettes
import com.nessunafiore.meisplayer.data.db.HistoryDao
import com.nessunafiore.meisplayer.data.db.MeisDb
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.data.settings.Settings
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.model.Track

/** The lists, the history and the settings of this phone behind [SyncData]. */
class AndroidSyncData(
    private val library: LibraryRepository, private val history: HistoryDao, private val settings: SettingsStore,
    private val origin: (String) -> String?, private val db: MeisDb,
) : SyncData {
    private val dao get() = library.playlistDao

    override fun <T> atomically(block: () -> T): T {
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            return block().also { w.setTransactionSuccessful() }
        } finally {
            w.endTransaction()
        }
    }

    override fun outline(): String {
        val ids = dao.trackIds()
        return dao.lists().joinToString("\n") { "${it.id}:${it.name}:${ids[it.id].orEmpty().joinToString(",")}" }
    }

    override fun lists() = dao.lists().map { PhoneList(it.id, it.name, it.isFavorites, it.source, dao.tracks(it.id)) }
    override fun createList(name: String, source: String?) = dao.create(name.ifBlank { "MeisPlayer" }, source)
    override fun renameList(id: Long, name: String) = dao.rename(id, name)
    override fun deleteList(id: Long) = dao.delete(id)
    override fun setTracks(id: Long, tracks: List<Track>) = dao.setTracks(id, tracks)

    override fun plays() = if (settings.value.historyEnabled) history.plays() else null
    override fun addPlays(plays: List<Pair<Long, Track>>) = history.receive(plays)
    override fun clearPlays(until: Long) = history.clearUntil(until)

    override fun settings() = values(settings.value)
    override fun isDefault(key: String, value: Any) = values(Settings())[key] == value

    override fun applySetting(key: String, value: Any): Boolean {
        val before = settings.value
        val next = when (key) {
            "theme" -> (value as? String)?.takeIf { it == "custom" || Palettes.byId(it) != null }?.let { before.copy(themeId = it) }
            "language" -> Language.fromCode(value as? String)?.let { before.copy(language = it) }
            "customPrimary" -> color(value)?.let { before.copy(customPrimary = it) }
            "customSecondary" -> color(value)?.let { before.copy(customSecondary = it) }
            "lyricsOnline" -> (value as? Boolean)?.let { before.copy(lyricsOnline = it) }
            else -> null
        }
        if (next == null || values(next) == values(before)) return false
        settings.update { next }
        return true
    }

    override fun videoOf(file: String) = origin(file)
    override fun written() = library.refreshLists()

    /** Named and written as on the desktop. */
    private fun values(s: Settings): Map<String, Any> = buildMap {
        put("theme", s.themeId)
        s.language?.let { put("language", it.code) }
        put("customPrimary", hex(s.customPrimary))
        put("customSecondary", hex(s.customSecondary))
        put("lyricsOnline", s.lyricsOnline)
    }

    private fun hex(color: Int) = "#%06X".format(java.util.Locale.ROOT, color and 0xFFFFFF)
    private fun color(value: Any) = (value as? String)?.takeIf { HEX.matches(it) }?.drop(1)?.toInt(16)

    private companion object { val HEX = Regex("#[0-9a-fA-F]{6}") }
}
