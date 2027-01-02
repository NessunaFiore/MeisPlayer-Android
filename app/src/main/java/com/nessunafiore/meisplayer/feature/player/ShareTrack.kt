package com.nessunafiore.meisplayer.feature.player

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.nessunafiore.meisplayer.model.Track

/** Lo que se puede compartir de una canción: su enlace o, si es un archivo del teléfono, el propio audio. Null si nada. */
fun shareIntent(context: Context, track: Track, link: String?): Intent? {
    val file = track.uri?.takeIf { it.startsWith("content://") }?.let(Uri::parse)
    return when {
        link != null && !track.isLocal -> Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, track.title).putExtra(Intent.EXTRA_TEXT, link)
        file != null -> Intent(Intent.ACTION_SEND).setType(runCatching { context.contentResolver.getType(file) }.getOrNull() ?: "audio/*")
            .putExtra(Intent.EXTRA_STREAM, file).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            // Así el permiso de lectura llega también a través del selector.
            .apply { clipData = ClipData.newRawUri(track.title, file) }
        else -> null
    }
}
