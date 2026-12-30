package com.nessunafiore.meisplayer.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Base SQLite única. Todo acceso pasa por los DAO, siempre fuera del hilo de interfaz. */
class MeisDb(context: Context) : SQLiteOpenHelper(context, "meis.db", null, 6) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE library(id TEXT PRIMARY KEY, title TEXT NOT NULL, artist TEXT, album TEXT,
               duration INTEGER, uri TEXT NOT NULL, folder TEXT, added INTEGER, cover TEXT)""",
        )
        db.execSQL("CREATE TABLE playlists(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, created INTEGER, source TEXT)")
        db.execSQL(
            """CREATE TABLE playlist_items(playlist_id INTEGER NOT NULL, position INTEGER NOT NULL,
               track_id TEXT NOT NULL, json TEXT NOT NULL, PRIMARY KEY(playlist_id, position))""",
        )
        db.execSQL(
            """CREATE TABLE downloads(id INTEGER PRIMARY KEY AUTOINCREMENT, video_id TEXT NOT NULL, title TEXT,
               artist TEXT, album TEXT, cover TEXT, duration INTEGER, status TEXT NOT NULL, progress INTEGER DEFAULT 0,
               error TEXT, uri TEXT, created INTEGER)""",
        )
        createHistory(db)
        createPhotos(db)
        createWrapped(db)
        createWrappedQuarters(db)
        // Favoritos es siempre la lista 1.
        db.execSQL("INSERT INTO playlists(id, name, created) VALUES (1, 'favorites', 0)")
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        if (old < 2) createHistory(db)
        if (old < 3) createPhotos(db)
        if (old < 4) db.execSQL("ALTER TABLE playlists ADD COLUMN source TEXT")
        if (old < 5) {
            createWrapped(db)
            backfillWrapped(db)
        }
        if (old < 6) {
            createWrappedQuarters(db)
            backfillWrappedQuarters(db)
        }
    }

    private fun createPhotos(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE artist_photos(name TEXT PRIMARY KEY, url TEXT NOT NULL, checked INTEGER NOT NULL, manual INTEGER NOT NULL)")
    }

    private fun createWrapped(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE wrapped_plays(year INTEGER NOT NULL, track_id TEXT NOT NULL, artist TEXT NOT NULL,
               json TEXT NOT NULL, plays INTEGER NOT NULL, duration_ms INTEGER NOT NULL, last_played INTEGER NOT NULL,
               PRIMARY KEY(year, track_id))""",
        )
        db.execSQL("CREATE INDEX idx_wrapped_year ON wrapped_plays(year)")
    }

    private fun createWrappedQuarters(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE wrapped_quarter_plays(year INTEGER NOT NULL, quarter INTEGER NOT NULL, track_id TEXT NOT NULL,
               artist TEXT NOT NULL, json TEXT NOT NULL, plays INTEGER NOT NULL, duration_ms INTEGER NOT NULL,
               last_played INTEGER NOT NULL, PRIMARY KEY(year, quarter, track_id))""",
        )
        db.execSQL("CREATE INDEX idx_wrapped_q ON wrapped_quarter_plays(year, quarter)")
    }

    /** Migra las escuchas existentes de play_history para no perder el año en curso. */
    private fun backfillWrapped(db: SQLiteDatabase) {
        db.execSQL(
            """INSERT OR IGNORE INTO wrapped_plays(year, track_id, artist, json, plays, duration_ms, last_played)
               SELECT CAST(strftime('%Y', played / 1000, 'unixepoch', 'localtime') AS INTEGER),
                      track_id, artist, json, COUNT(*), 0, MAX(played)
               FROM play_history
               GROUP BY CAST(strftime('%Y', played / 1000, 'unixepoch', 'localtime') AS INTEGER), track_id""",
        )
    }

    private fun backfillWrappedQuarters(db: SQLiteDatabase) {
        db.execSQL(
            """INSERT OR IGNORE INTO wrapped_quarter_plays(year, quarter, track_id, artist, json, plays, duration_ms, last_played)
               SELECT CAST(strftime('%Y', played / 1000, 'unixepoch', 'localtime') AS INTEGER),
                      ((CAST(strftime('%m', played / 1000, 'unixepoch', 'localtime') AS INTEGER) - 1) / 3) + 1,
                      track_id, artist, json, COUNT(*), 0, MAX(played)
               FROM play_history
               GROUP BY CAST(strftime('%Y', played / 1000, 'unixepoch', 'localtime') AS INTEGER),
                        ((CAST(strftime('%m', played / 1000, 'unixepoch', 'localtime') AS INTEGER) - 1) / 3) + 1,
                        track_id""",
        )
    }

    private fun createHistory(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE play_history(id INTEGER PRIMARY KEY AUTOINCREMENT, track_id TEXT NOT NULL,
               artist TEXT NOT NULL, genre TEXT NOT NULL, json TEXT NOT NULL, played INTEGER NOT NULL)""",
        )
        db.execSQL("CREATE INDEX idx_history_track ON play_history(track_id)")
    }

    companion object { const val FAVORITES_ID = 1L }
}
