package com.nessunafiore.meisplayer.download

import android.content.Context
import android.net.Uri

/** Qué canciones en línea ya tienen su archivo en el teléfono. */
class SavedFiles(private val context: Context, private val fileOf: (String) -> String?) {
    /** El archivo, si sigue ahí: pudo borrarse desde fuera. */
    fun get(videoId: String): Uri? = fileOf(videoId)?.let(Uri::parse)?.takeIf(::readable)

    private fun readable(file: Uri) = runCatching { context.contentResolver.openAssetFileDescriptor(file, "r")?.use { true } }.getOrNull() == true
}
