package com.nessunafiore.meisplayer.download

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** Mueve un archivo ya descargado a Música/MeisPlayer. En Android 10+ usa MediaStore (sin permisos extra). */
object MediaStoreSaver {
    private const val FOLDER = "MeisPlayer"

    fun save(context: Context, file: File, displayName: String): Uri? {
        val mime = when (file.extension.lowercase()) {
            "m4a", "mp4" -> "audio/mp4"; "webm" -> "audio/webm"; "opus", "ogg" -> "audio/ogg"; "mp3" -> "audio/mpeg"
            else -> "audio/*"
        }
        val name = "$displayName.${file.extension}"
        return if (Build.VERSION.SDK_INT >= 29) saveScoped(context, file, name, mime) else saveLegacy(context, file, name)
    }

    private fun saveScoped(context: Context, file: File, name: String, mime: String): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, name)
            put(MediaStore.Audio.Media.MIME_TYPE, mime)
            put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$FOLDER")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
            uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null); null
        }
    }

    /** Lo que ocupan las descargas, también las que ya no están en el historial. */
    fun usedBytes(context: Context): Long = runCatching {
        val (where, folder) = if (Build.VERSION.SDK_INT >= 29) "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?" to "${Environment.DIRECTORY_MUSIC}/$FOLDER/%"
        else @Suppress("DEPRECATION") "${MediaStore.Audio.Media.DATA} LIKE ?" to "%/${Environment.DIRECTORY_MUSIC}/$FOLDER/%"
        context.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Audio.Media.SIZE), where, arrayOf(folder), null)?.use { c ->
            var sum = 0L
            while (c.moveToNext()) sum += c.getLong(0)
            sum
        }
    }.getOrNull() ?: 0L

    @Suppress("DEPRECATION")
    private fun saveLegacy(context: Context, file: File, name: String): Uri? {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), FOLDER).apply { mkdirs() }
        val dest = File(dir, name)
        file.copyTo(dest, overwrite = true)
        MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), null, null)
        return Uri.fromFile(dest)
    }

    fun safeName(artist: String, title: String): String =
        "$artist - $title".replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(120).ifBlank { "audio" }
}
