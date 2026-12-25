package com.nessunafiore.meisplayer.data.db

import android.content.ContentValues
import com.nessunafiore.meisplayer.model.Track

/** Historial de escucha, solo en el teléfono (igual que play_history del escritorio). */
class HistoryDao(private val db: MeisDb) {
    fun record(t: Track) {
        val w = db.writableDatabase
        w.insert("play_history", null, ContentValues().apply {
            put("track_id", t.id); put("artist", t.artist); put("genre", t.genre)
            put("json", t.toJson()); put("played", System.currentTimeMillis())
        })
        w.execSQL("DELETE FROM play_history WHERE id <= (SELECT MAX(id) FROM play_history) - $KEEP")
    }

    fun count(): Int = db.readableDatabase.rawQuery("SELECT COUNT(*) FROM play_history", null).use { it.moveToFirst(); it.getInt(0) }
    fun clear() { db.writableDatabase.delete("play_history", null, null) }

    fun recent(limit: Int): List<Track> = tracks("MAX(id) DESC", limit)
    fun frequent(limit: Int): List<Track> = tracks("COUNT(*) DESC, MAX(id) DESC", limit)

    // order es siempre una constante de esta clase.
    private fun tracks(order: String, limit: Int): List<Track> = db.readableDatabase.rawQuery(
        """SELECT json FROM play_history WHERE id IN
           (SELECT MAX(id) FROM play_history GROUP BY track_id ORDER BY $order LIMIT $limit)""", null,
    ).use { c -> buildList { while (c.moveToNext()) Track.fromJson(c.getString(0))?.let(::add) } }.let { found ->
        val rank = ids(order, limit).withIndex().associate { it.value to it.index }
        found.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
    }

    private fun ids(order: String, limit: Int): List<String> = db.readableDatabase.rawQuery(
        "SELECT track_id FROM play_history GROUP BY track_id ORDER BY $order LIMIT $limit", null,
    ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

    /** Artista y una canción suya, para usar su portada. */
    fun topArtists(limit: Int): List<Track> = db.readableDatabase.rawQuery(
        """SELECT h.json FROM play_history h JOIN
           (SELECT MAX(id) AS last, COUNT(*) AS plays FROM play_history WHERE artist <> '' GROUP BY artist) a
           ON h.id = a.last ORDER BY a.plays DESC, a.last DESC LIMIT $limit""", null,
    ).use { c -> buildList { while (c.moveToNext()) Track.fromJson(c.getString(0))?.let(::add) } }

    fun genres(): Map<String, Int> = db.readableDatabase.rawQuery(
        "SELECT genre, COUNT(*) FROM play_history WHERE genre <> '' GROUP BY genre", null,
    ).use { c -> buildMap { while (c.moveToNext()) put(c.getString(0), c.getInt(1)) } }

    companion object { private const val KEEP = 2000 }
}
