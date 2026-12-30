package com.nessunafiore.meisplayer.data.db

import android.content.ContentValues
import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.model.Track

class PlaylistDao(private val db: MeisDb) {
    fun lists(): List<Playlist> = db.readableDatabase.rawQuery(
        """SELECT p.id, p.name, (SELECT COUNT(*) FROM playlist_items i WHERE i.playlist_id = p.id),
           (SELECT i.json FROM playlist_items i WHERE i.playlist_id = p.id ORDER BY i.position LIMIT 1),
           p.source
           FROM playlists p ORDER BY p.id""",
        null,
    ).use { c ->
        buildList { while (c.moveToNext()) add(Playlist(c.getLong(0), c.getString(1), c.getInt(2), c.getLong(0) == MeisDb.FAVORITES_ID, c.getString(3)?.let(Track::fromJson)?.coverUrl, c.getString(4))) }
    }

    /** Copia ya guardada de una lista de internet. */
    fun findBySource(source: String): Long? = db.readableDatabase.rawQuery(
        "SELECT id FROM playlists WHERE source=? LIMIT 1", arrayOf(source),
    ).use { if (it.moveToFirst()) it.getLong(0) else null }

    fun create(name: String, source: String? = null): Long = db.writableDatabase.insert(
        "playlists", null, ContentValues().apply { put("name", name); put("created", System.currentTimeMillis()); put("source", source) },
    )

    fun rename(id: Long, name: String) {
        db.writableDatabase.update("playlists", ContentValues().apply { put("name", name) }, "id=?", arrayOf(id.toString()))
    }

    fun delete(id: Long) {
        if (id == MeisDb.FAVORITES_ID) return
        val w = db.writableDatabase
        w.delete("playlist_items", "playlist_id=?", arrayOf(id.toString()))
        w.delete("playlists", "id=?", arrayOf(id.toString()))
    }

    fun tracks(id: Long): List<Track> = db.readableDatabase.rawQuery(
        "SELECT json FROM playlist_items WHERE playlist_id=? ORDER BY position", arrayOf(id.toString()),
    ).use { c -> buildList { while (c.moveToNext()) Track.fromJson(c.getString(0))?.let(::add) } }

    fun contains(id: Long, trackId: String): Boolean = db.readableDatabase.rawQuery(
        "SELECT 1 FROM playlist_items WHERE playlist_id=? AND track_id=? LIMIT 1", arrayOf(id.toString(), trackId),
    ).use { it.moveToFirst() }

    fun add(id: Long, tracks: List<Track>) {
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            var pos = w.rawQuery("SELECT COALESCE(MAX(position)+1,0) FROM playlist_items WHERE playlist_id=?", arrayOf(id.toString()))
                .use { it.moveToFirst(); it.getInt(0) }
            for (t in tracks) {
                if (contains(id, t.id)) continue
                w.insert(
                    "playlist_items", null,
                    ContentValues().apply { put("playlist_id", id); put("position", pos++); put("track_id", t.id); put("json", t.toJson()) },
                )
            }
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    fun remove(id: Long, trackId: String) {
        db.writableDatabase.delete("playlist_items", "playlist_id=? AND track_id=?", arrayOf(id.toString(), trackId))
    }

    /** Pone o quita de favoritos; devuelve true si queda marcada. */
    fun toggleFavorite(track: Track): Boolean {
        return if (contains(MeisDb.FAVORITES_ID, track.id)) {
            remove(MeisDb.FAVORITES_ID, track.id); false
        } else {
            add(MeisDb.FAVORITES_ID, listOf(track)); true
        }
    }

    fun favoriteIds(): Set<String> = db.readableDatabase.rawQuery(
        "SELECT track_id FROM playlist_items WHERE playlist_id=1", null,
    ).use { c -> buildSet { while (c.moveToNext()) add(c.getString(0)) } }
}
