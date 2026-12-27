package com.nessunafiore.meisplayer.feature.spotify

import android.content.Context
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.spotify.ImportResult
import com.nessunafiore.meisplayer.spotify.SpotifyProblem

/** Mensaje de cada motivo. */
fun SpotifyProblem.text(): Int = when (this) {
    SpotifyProblem.PERMISSION -> R.string.spotify_errorPermission
    SpotifyProblem.AUTH -> R.string.spotify_errorAuth
    SpotifyProblem.NETWORK -> R.string.spotify_errorNetwork
    SpotifyProblem.WAIT -> R.string.spotify_errorWait
    SpotifyProblem.PRIVATE -> R.string.spotify_errorPrivate
    SpotifyProblem.LINK -> R.string.spotify_errorLink
    SpotifyProblem.OTHER -> R.string.spotify_errorOther
}

fun ImportResult.text(context: Context): String {
    val saved = context.getString(R.string.spotify_imported, found.toString(), total.toString())
    return if (cut) "$saved. ${context.getString(R.string.spotify_limit)}" else saved
}
