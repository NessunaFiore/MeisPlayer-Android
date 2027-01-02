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

/** Enlace público de una canción en línea, o null. */
fun Track.shareLink(): String? = link ?: youtubeId?.let { "https://music.youtube.com/watch?v=$it" }

/** Enlace público de un álbum o playlist por su identificador ([com.nessunafiore.meisplayer.model.Playlist.source]), o null si no tiene. */
fun listLink(source: String?): String? = when {
    source == null -> null
    source.startsWith("spotify:") -> "https://open.spotify.com/playlist/" + source.removePrefix("spotify:")
    source.startsWith("MPRE") -> "https://music.youtube.com/browse/$source"
    source.startsWith("UC") -> "https://music.youtube.com/channel/$source"
    source.startsWith("VL") -> "https://music.youtube.com/playlist?list=" + source.removePrefix("VL")
    source.startsWith("PL") || source.startsWith("OLAK") || source.startsWith("RD") -> "https://music.youtube.com/playlist?list=$source"
    else -> null
}

/** Lo que no cabe en un mensaje se resume. */
private const val SHARED = 50

/** Una lista sin enlace propio se comparte escrita: su nombre y sus canciones, cada una con su enlace si lo tiene. */
fun listText(title: String, tracks: List<Track>, more: (Int) -> String): String = buildString {
    append(title)
    for (t in tracks.take(SHARED)) {
        append("\n• ").append(t.title)
        if (t.artist.isNotBlank()) append(" — ").append(t.artist)
        if (!t.isLocal) t.shareLink()?.let { append("\n  ").append(it) }
    }
    if (tracks.size > SHARED) append("\n").append(more(tracks.size - SHARED))
}
