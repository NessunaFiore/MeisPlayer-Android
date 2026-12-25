package com.nessunafiore.meisplayer.data.db

import android.content.ContentValues
import com.nessunafiore.meisplayer.model.Track

class LibraryDao(private val db: MeisDb) {
    fun all(): List<Track> = db.readableDatabase.rawQuery(
        "SELECT id,title,artist,album,duration,uri,folder,added,cover FROM library", null,
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(
                Track(
                    id = c.getString(0), title = c.getString(1), artist = c.getString(2) ?: "",
                    album = c.getString(3) ?: "", durationMs = c.getLong(4), uri = c.getString(5),
                    folder = c.getString(6) ?: "", addedAt = c.getLong(7), coverUrl = c.getString(8),
                ),
            )
        }
    }

    /** Sustituye toda la biblioteca en una transacción. */
    fun replaceAll(tracks: List<Track>) {
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            w.delete("library", null, null)
            for (t in tracks) {
                w.insert(
                    "library", null,
                    ContentValues().apply {
                        put("id", t.id); put("title", t.title); put("artist", t.artist); put("album", t.album)
                        put("duration", t.durationMs); put("uri", t.uri); put("folder", t.folder)
                        put("added", t.addedAt); put("cover", t.coverUrl)
                    },
                )
            }
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }
}
