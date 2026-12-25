package com.nessunafiore.meisplayer.data.db

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase

/** Foto elegida para un artista; [url] vacía significa "se buscó y no hay una fiable". */
data class ArtistPhoto(val name: String, val url: String, val checkedAt: Long, val manual: Boolean)

class ArtistPhotoDao(private val db: MeisDb) {
    fun all(): List<ArtistPhoto> = db.readableDatabase.rawQuery("SELECT name, url, checked, manual FROM artist_photos", null).use { c ->
        buildList { while (c.moveToNext()) add(ArtistPhoto(c.getString(0), c.getString(1), c.getLong(2), c.getInt(3) == 1)) }
    }

    fun save(photo: ArtistPhoto) {
        val values = ContentValues().apply {
            put("name", photo.name); put("url", photo.url); put("checked", photo.checkedAt); put("manual", if (photo.manual) 1 else 0)
        }
        db.writableDatabase.insertWithOnConflict("artist_photos", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
}
