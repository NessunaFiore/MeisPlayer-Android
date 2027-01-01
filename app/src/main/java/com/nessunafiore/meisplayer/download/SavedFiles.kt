package com.nessunafiore.meisplayer.download

import android.content.Context
import android.net.Uri

/** Qué canciones en línea ya tienen su archivo en el teléfono. */
class SavedFiles(private val context: Context, private val fileOf: (String) -> String?) {
    /** El archivo, si sigue ahí: pudo borrarse desde fuera. */
    fun get(videoId: String): Uri? = fileOf(videoId)?.let(Uri::parse)?.takeIf(::readable)

    /** Android da una dirección de portada a cada álbum, aunque no tenga imagen. */
    fun exists(cover: String) = readable(Uri.parse(cover))

    private fun readable(file: Uri) = runCatching { context.contentResolver.openAssetFileDescriptor(file, "r")?.use { true } }.getOrNull() == true
}
