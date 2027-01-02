package com.nessunafiore.meisplayer.data.db

import android.content.ContentValues
import com.nessunafiore.meisplayer.model.Track
import java.util.Calendar

/** Historial de escucha, solo en el teléfono (igual que play_history del escritorio). */
class HistoryDao(private val db: MeisDb) {
    fun record(t: Track) {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val quarter = (cal.get(Calendar.MONTH) / 3) + 1
        val json = t.toJson()
        val dur = t.durationMs.coerceAtLeast(0L)
        val w = db.writableDatabase
        w.insert("play_history", null, ContentValues().apply {
            put("track_id", t.id); put("artist", t.artist); put("genre", t.genre)
            put("json", json); put("played", now)
        })
        trim()
        w.execSQL(
            """INSERT INTO wrapped_plays(year, track_id, artist, json, plays, duration_ms, last_played)
               VALUES(?, ?, ?, ?, 1, ?, ?)
               ON CONFLICT(year, track_id) DO UPDATE SET
                 artist = excluded.artist,
                 json = excluded.json,
                 plays = plays + 1,
                 duration_ms = duration_ms + excluded.duration_ms,
                 last_played = excluded.last_played""",
            arrayOf<Any>(year, t.id, t.artist, json, dur, now),
        )
        w.execSQL(
            """INSERT INTO wrapped_quarter_plays(year, quarter, track_id, artist, json, plays, duration_ms, last_played)
               VALUES(?, ?, ?, ?, ?, 1, ?, ?)
               ON CONFLICT(year, quarter, track_id) DO UPDATE SET
                 artist = excluded.artist,
                 json = excluded.json,
                 plays = plays + 1,
                 duration_ms = duration_ms + excluded.duration_ms,
                 last_played = excluded.last_played""",
            arrayOf<Any>(year, quarter, t.id, t.artist, json, dur, now),
        )
    }

    private fun trim() = db.writableDatabase.execSQL(
        "DELETE FROM play_history WHERE id NOT IN (SELECT id FROM play_history ORDER BY played DESC, id DESC LIMIT $KEEP)",
    )

    /** Cada escucha con su momento, en segundos desde 1970. */
    fun plays(): List<Pair<Long, Track>> = db.readableDatabase.rawQuery("SELECT played, json FROM play_history", null)
        .use { c -> buildList { while (c.moveToNext()) Track.fromJson(c.getString(1))?.let { add(c.getLong(0) / 1000 to it) } } }

    /** Escuchas de otros equipos: sirven para las recomendaciones, no suman al resumen anual de este. */
    fun receive(plays: List<Pair<Long, Track>>) {
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            for ((at, t) in plays) w.insert("play_history", null, ContentValues().apply {
                put("track_id", t.id); put("artist", t.artist); put("genre", t.genre)
                put("json", t.toJson()); put("played", at * 1000)
            })
            trim()
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    /** Se borró el historial en otro equipo. */
    fun clearUntil(seconds: Long) { db.writableDatabase.delete("play_history", "played / 1000 <= ?", arrayOf(seconds.toString())) }

    fun count(): Int = db.readableDatabase.rawQuery("SELECT COUNT(*) FROM play_history", null).use { it.moveToFirst(); it.getInt(0) }
    fun clear() {
        val w = db.writableDatabase
        w.delete("play_history", null, null)
        w.delete("wrapped_plays", null, null)
        w.delete("wrapped_quarter_plays", null, null)
    }

    fun recent(limit: Int): List<Track> = tracks("MAX(played) DESC, MAX(id) DESC", limit)

    /** Pistas reproducidas recientemente cuyo videoId está completamente en caché sin conexión. */
    fun tracksByVideoIds(videoIds: Set<String>): List<Track> {
        if (videoIds.isEmpty()) return emptyList()
        return tracks("MAX(id) DESC", 400).filter { t ->
            val vid = t.videoId
            vid != null && vid in videoIds
        }
    }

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

    companion object { private const val KEEP = 2000 }
}
