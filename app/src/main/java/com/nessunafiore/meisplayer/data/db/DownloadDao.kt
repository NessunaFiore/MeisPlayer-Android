package com.nessunafiore.meisplayer.data.db

import android.content.ContentValues

data class DownloadRow(
    val id: Long, val videoId: String, val title: String, val artist: String, val album: String,
    val cover: String?, val durationMs: Long, val status: String, val progress: Int, val error: String?, val uri: String?,
)

object DownloadStatus {
    const val PENDING = "pending"; const val RUNNING = "running"; const val DONE = "done"
    const val FAILED = "failed"; const val SKIPPED = "skipped"
}

class DownloadDao(private val db: MeisDb) {
    fun all(): List<DownloadRow> = db.readableDatabase.rawQuery(
        "SELECT id,video_id,title,artist,album,cover,duration,status,progress,error,uri FROM downloads ORDER BY id DESC", null,
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(
                DownloadRow(
                    c.getLong(0), c.getString(1), c.getString(2) ?: "", c.getString(3) ?: "", c.getString(4) ?: "",
                    c.getString(5), c.getLong(6), c.getString(7), c.getInt(8), c.getString(9), c.getString(10),
                ),
            )
        }
    }

    /** Archivo ya descargado de una canción en línea. */
    fun fileOf(videoId: String): String? = db.readableDatabase.rawQuery(
        "SELECT uri FROM downloads WHERE video_id=? AND status='done' AND uri IS NOT NULL ORDER BY id DESC LIMIT 1", arrayOf(videoId),
    ).use { if (it.moveToFirst()) it.getString(0) else null }

    /** De qué canción en línea salió un archivo de este teléfono. */
    fun videoOf(file: String): String? {
        // El mismo archivo puede nombrarse con otro volumen; su número no cambia.
        val number = if (file.startsWith("content://media/")) "content://media/%/" + file.substringAfterLast('/') else file
        return db.readableDatabase.rawQuery(
            "SELECT video_id FROM downloads WHERE status='done' AND (uri=? OR uri LIKE ?) ORDER BY id DESC LIMIT 1", arrayOf(file, number),
        ).use { if (it.moveToFirst()) it.getString(0) else null }
    }

    fun insert(videoId: String, title: String, artist: String, album: String, cover: String?, durationMs: Long): Long =
        db.writableDatabase.insert(
            "downloads", null,
            ContentValues().apply {
                put("video_id", videoId); put("title", title); put("artist", artist); put("album", album)
                put("cover", cover); put("duration", durationMs); put("status", DownloadStatus.PENDING)
                put("created", System.currentTimeMillis())
            },
        )

    fun update(id: Long, status: String, progress: Int = 0, error: String? = null, uri: String? = null) {
        db.writableDatabase.update(
            "downloads", ContentValues().apply {
                put("status", status); put("progress", progress); put("error", error)
                if (uri != null) put("uri", uri)
            },
            "id=?", arrayOf(id.toString()),
        )
    }

    /** Guarda los datos reconocidos, para que la lista muestre la canción y no el título del video. */
    fun describe(row: DownloadRow) {
        val values = ContentValues().apply { put("title", row.title); put("artist", row.artist); put("album", row.album); put("cover", row.cover) }
        db.writableDatabase.update("downloads", values, "id=?", arrayOf(row.id.toString()))
    }

    fun delete(id: Long) { db.writableDatabase.delete("downloads", "id=?", arrayOf(id.toString())) }

    /** Registra una canción no encontrada (p. ej. al importar de Spotify) en el historial de fallos. */
    fun recordNotFound(title: String, artist: String, album: String, cover: String?, durationMs: Long) {
        db.writableDatabase.insert(
            "downloads", null,
            ContentValues().apply {
                put("video_id", ""); put("title", title); put("artist", artist); put("album", album)
                put("cover", cover); put("duration", durationMs); put("status", DownloadStatus.FAILED)
                put("progress", 0); put("error", "not_found"); put("created", System.currentTimeMillis())
            },
        )
    }
    /** Vacía el historial; lo que falta por bajar se queda. */
    fun clearFinished() { db.writableDatabase.delete("downloads", "status NOT IN ('pending','running')", null) }

    /** Lo que estaba a medias al cerrar la app vuelve a pendiente (igual que en el escritorio). */
    fun resetRunning() {
        db.writableDatabase.execSQL("UPDATE downloads SET status='pending', progress=0 WHERE status='running'")
    }
}
