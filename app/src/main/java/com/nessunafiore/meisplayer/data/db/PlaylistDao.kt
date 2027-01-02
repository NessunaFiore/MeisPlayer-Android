package com.nessunafiore.meisplayer.data.db

import android.content.ContentValues
import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.model.Track

/** Cómo está una lista: su nombre y las claves de sus canciones, en orden. */
data class ListState(val id: Long, val name: String, val trackIds: List<String>)

class PlaylistDao(private val db: MeisDb) {
    fun lists(): List<Playlist> = db.readableDatabase.rawQuery(
        """SELECT p.id, p.name, (SELECT COUNT(*) FROM playlist_items i WHERE i.playlist_id = p.id),
           (SELECT i.json FROM playlist_items i WHERE i.playlist_id = p.id ORDER BY i.position LIMIT 1),
           p.source
           FROM playlists p ORDER BY p.id""",
        null,
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                val first = c.getString(3)?.let(Track::fromJson)
                add(Playlist(c.getLong(0), c.getString(1), c.getInt(2), c.getLong(0) == MeisDb.FAVORITES_ID, first?.coverUrl, c.getString(4), first?.artist.orEmpty()))
            }
        }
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

    /** Listas donde ya está una canción. */
    fun listsWith(trackId: String): Set<Long> = db.readableDatabase.rawQuery("SELECT playlist_id FROM playlist_items WHERE track_id=?", arrayOf(trackId))
        .use { c -> buildSet { while (c.moveToNext()) add(c.getLong(0)) } }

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

    /** Pone exactamente estas canciones, en este orden, de una vez. */
    fun setTracks(id: Long, tracks: List<Track>) {
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            replace(id, tracks)
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    private fun replace(id: Long, tracks: List<Track>) {
        db.writableDatabase.delete("playlist_items", "playlist_id=?", arrayOf(id.toString()))
        add(id, tracks)
    }

    /**
     * Cambia una lista de una vez, o la crea si [id] es 0. Devuelve cómo estaba y cómo queda;
     * nulo si la lista ya no existe.
     */
    fun edit(id: Long, name: String, source: String?, change: (List<Track>) -> List<Track>): Pair<ListState?, ListState>? {
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            val before = lists().firstOrNull { it.id == id }
            if (before == null && id != 0L) return null
            val target = before?.id ?: create(name, source?.takeIf { findBySource(it) == null })
            if (before != null && !before.isFavorites && before.name != name) rename(id, name)
            val old = if (before == null) emptyList() else tracks(target)
            val now = change(old)
            val was = before?.let { ListState(it.id, it.name, old.map(Track::id)) }
            if (now != old) replace(target, now)
            w.setTransactionSuccessful()
            val after = lists().first { it.id == target }
            return was to ListState(target, after.name, tracks(target).map(Track::id))
        } finally {
            w.endTransaction()
        }
    }

    /** Las claves de las canciones de cada lista, sin leerlas enteras. */
    fun trackIds(): Map<Long, List<String>> = db.readableDatabase.rawQuery(
        "SELECT playlist_id, track_id FROM playlist_items ORDER BY playlist_id, position", null,
    ).use { c -> buildMap<Long, MutableList<String>> { while (c.moveToNext()) getOrPut(c.getLong(0)) { mutableListOf() }.add(c.getString(1)) } }

    /** Canciones en línea guardadas en cualquier lista, sin repetir; las de Favoritos van primero. */
    fun onlineTracks(): List<Track> = db.readableDatabase.rawQuery("SELECT json FROM playlist_items ORDER BY playlist_id, position", null)
        .use { c -> buildList { while (c.moveToNext()) Track.fromJson(c.getString(0))?.takeIf { it.isStream }?.let(::add) } }.distinctBy { it.id }

    /** Canciones guardadas que no tienen nada que abrir en este teléfono. */
    fun lost(): List<Track> = db.readableDatabase.rawQuery("SELECT json FROM playlist_items", null)
        .use { c -> buildList { while (c.moveToNext()) Track.fromJson(c.getString(0))?.takeIf { it.isLost }?.let(::add) } }.distinctBy { it.id }

    /** Cambia los datos de una canción en todas las listas; su clave y su lugar son los mismos. */
    fun update(track: Track) {
        db.writableDatabase.update("playlist_items", ContentValues().apply { put("json", track.toJson()) }, "track_id=?", arrayOf(track.id))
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
