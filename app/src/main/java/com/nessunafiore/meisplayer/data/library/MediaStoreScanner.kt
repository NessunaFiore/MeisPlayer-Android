package com.nessunafiore.meisplayer.data.library

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.nessunafiore.meisplayer.model.Track

/** Lee el audio del dispositivo desde MediaStore (sin recorrer el disco a mano). */
class MediaStoreScanner(private val context: Context) {
    /** Null si el sistema no responde, que no es lo mismo que no tener canciones. */
    fun scan(): List<Track>? {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val folderCol = if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA
        val projection = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATE_ADDED, folderCol,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC}!=0 AND ${MediaStore.Audio.Media.DURATION}>=?"
        val out = ArrayList<Track>()
        val rows = context.contentResolver.query(collection, projection, selection, arrayOf("30000"), null) ?: return null
        rows.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val artist = c.getString(2).orEmpty().takeUnless { it == "<unknown>" } ?: ""
                val album = c.getString(3).orEmpty().takeUnless { it.isBlank() || it == "<unknown>" } ?: ""
                val folder = c.getString(7).orEmpty().let {
                    if (Build.VERSION.SDK_INT >= 29) it.trimEnd('/') else it.substringBeforeLast('/').substringAfter("/0/", it)
                }
                out.add(
                    Track(
                        id = "local:$id", title = c.getString(1).orEmpty(), artist = artist, album = album,
                        durationMs = c.getLong(4),
                        uri = ContentUris.withAppendedId(collection, id).toString(),
                        coverUrl = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), c.getLong(5)).toString(),
                        folder = folder, addedAt = c.getLong(6),
                    ),
                )
            }
        }
        return out
    }
}
