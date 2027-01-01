package com.nessunafiore.meisplayer.wrapped

import android.content.ContentValues
import com.nessunafiore.meisplayer.data.db.MeisDb
import com.nessunafiore.meisplayer.link.LostTracks
import com.nessunafiore.meisplayer.model.Track

/** Consultas anuales y trimestrales para Wrapped sobre `wrapped_plays` y `wrapped_quarter_plays`. */
class WrappedDao(private val db: MeisDb) {
    data class Row(val track: Track, val artist: String, val plays: Int, val durationMs: Long)

    fun yearRows(year: Int): List<Row> = db.readableDatabase.rawQuery(
        "SELECT json, artist, plays, duration_ms FROM wrapped_plays WHERE year=? ORDER BY plays DESC, last_played DESC",
        arrayOf(year.toString()),
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                val track = Track.fromJson(c.getString(0)) ?: continue
                add(Row(track, c.getString(1), c.getInt(2), c.getLong(3)))
            }
        }
    }

    fun quarterRows(year: Int, quarter: Int): List<Row> = db.readableDatabase.rawQuery(
        "SELECT json, artist, plays, duration_ms FROM wrapped_quarter_plays WHERE year=? AND quarter=? ORDER BY plays DESC, last_played DESC",
        arrayOf(year.toString(), quarter.toString()),
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                val track = Track.fromJson(c.getString(0)) ?: continue
                add(Row(track, c.getString(1), c.getInt(2), c.getLong(3)))
            }
        }
    }

    /** Completa los datos de una canción sin tocar sus escuchas. */
    fun update(track: Track) {
        val json = ContentValues().apply { put("json", track.toJson()) }
        for (table in TABLES) db.writableDatabase.update(table, json, "track_id=?", arrayOf(track.id))
    }

    /** Reemplaza de forma idempotente las escuchas anuales o trimestrales sincronizadas desde la PC. */
    fun replacePcPeriod(year: Int, quarter: Int, rows: List<Row>) {
        val now = System.currentTimeMillis()
        // Lo que ya se completó aquí no se pierde cuando la PC vuelve a mandar su resumen.
        val before = (if (quarter == 0) yearRows(year) else quarterRows(year, quarter)).associate { it.track.id to it.track }
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            if (quarter == 0) {
                w.delete("wrapped_plays", "year=? AND track_id LIKE 'pc:%'", arrayOf(year.toString()))
                for (r in rows) {
                    if (r.plays <= 0) continue
                    val key = if (r.track.id.startsWith("pc:")) r.track.id else "pc:${r.track.id}"
                    w.insertWithOnConflict(
                        "wrapped_plays",
                        null,
                        ContentValues().apply {
                            put("year", year)
                            put("track_id", key)
                            put("artist", r.artist)
                            put("json", keep(r.track.copy(id = key), before[key]).toJson())
                            put("plays", r.plays)
                            put("duration_ms", r.durationMs.coerceAtLeast(0L))
                            put("last_played", now)
                        },
                        android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
                    )
                }
            } else {
                w.delete(
                    "wrapped_quarter_plays",
                    "year=? AND quarter=? AND track_id LIKE 'pc:%'",
                    arrayOf(year.toString(), quarter.toString()),
                )
                for (r in rows) {
                    if (r.plays <= 0) continue
                    val key = if (r.track.id.startsWith("pc:")) r.track.id else "pc:${r.track.id}"
                    w.insertWithOnConflict(
                        "wrapped_quarter_plays",
                        null,
                        ContentValues().apply {
                            put("year", year)
                            put("quarter", quarter)
                            put("track_id", key)
                            put("artist", r.artist)
                            put("json", keep(r.track.copy(id = key), before[key]).toJson())
                            put("plays", r.plays)
                            put("duration_ms", r.durationMs.coerceAtLeast(0L))
                            put("last_played", now)
                        },
                        android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
                    )
                }
            }
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    companion object {
        private val TABLES = listOf("wrapped_plays", "wrapped_quarter_plays")

        fun keep(sent: Track, known: Track?) = if (known == null || sent.coverUrl != null) sent else LostTracks.complete(sent, known)
    }
}
