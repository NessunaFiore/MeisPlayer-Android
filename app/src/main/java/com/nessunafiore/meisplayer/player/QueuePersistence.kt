package com.nessunafiore.meisplayer.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.nessunafiore.meisplayer.model.Track
import org.json.JSONArray

/** Guarda y restaura cola, pista y posición (igual que player/persistence.rs del escritorio). */
class QueuePersistence(context: Context) {
    private val prefs = context.getSharedPreferences("queue", Context.MODE_PRIVATE)

    fun save(player: Player) {
        val tracks = (0 until player.mediaItemCount).mapNotNull { player.getMediaItemAt(it).toTrack() }.take(MAX)
        prefs.edit().putString("tracks", JSONArray(tracks.map { it.toJson() }).toString())
            .putInt("index", player.currentMediaItemIndex.coerceAtLeast(0)).putLong("pos", player.currentPosition.coerceAtLeast(0)).apply()
    }

    fun restore(): Triple<List<MediaItem>, Int, Long>? {
        val raw = prefs.getString("tracks", null) ?: return null
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return null
        val tracks = (0 until arr.length()).mapNotNull { Track.fromJson(arr.getString(it)) }
        if (tracks.isEmpty()) return null
        return Triple(tracks.map(Track::toMediaItem), prefs.getInt("index", 0).coerceIn(tracks.indices), prefs.getLong("pos", 0))
    }

    companion object { private const val MAX = 500 }
}
