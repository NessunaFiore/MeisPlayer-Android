package com.nessunafiore.meisplayer.player

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.nessunafiore.meisplayer.model.Track

const val STREAM_SCHEME = "meis"
private const val EXTRA_JSON = "track_json"
private const val EXTRA_ROOM = "room_id"

/** [room] es el id de la canción en la cola de una party online. */
fun Track.toMediaItem(room: String? = null): MediaItem {
    val source = uri ?: "$STREAM_SCHEME://stream/$videoId"
    val meta = MediaMetadata.Builder()
        .setTitle(title).setArtist(artist).setAlbumTitle(album)
        .setArtworkUri(coverUrl?.let(Uri::parse))
        .setExtras(Bundle().apply { putString(EXTRA_JSON, toJson()); if (room != null) putString(EXTRA_ROOM, room) })
        .build()
    return MediaItem.Builder().setMediaId(id).setUri(source).setMediaMetadata(meta).build()
}

fun MediaItem.roomId(): String? = mediaMetadata.extras?.getString(EXTRA_ROOM)

fun MediaItem.toTrack(): Track? =
    mediaMetadata.extras?.getString(EXTRA_JSON)?.let(Track::fromJson)
