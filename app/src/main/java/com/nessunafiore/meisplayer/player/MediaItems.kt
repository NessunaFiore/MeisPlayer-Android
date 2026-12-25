package com.nessunafiore.meisplayer.player

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.nessunafiore.meisplayer.model.Track

const val STREAM_SCHEME = "meis"
private const val EXTRA_JSON = "track_json"

fun Track.toMediaItem(): MediaItem {
    val source = uri ?: "$STREAM_SCHEME://stream/$videoId"
    val meta = MediaMetadata.Builder()
        .setTitle(title).setArtist(artist).setAlbumTitle(album)
        .setArtworkUri(coverUrl?.let(Uri::parse))
        .setExtras(Bundle().apply { putString(EXTRA_JSON, toJson()) })
        .build()
    return MediaItem.Builder().setMediaId(id).setUri(source).setMediaMetadata(meta).build()
}

fun MediaItem.toTrack(): Track? =
    mediaMetadata.extras?.getString(EXTRA_JSON)?.let(Track::fromJson)
