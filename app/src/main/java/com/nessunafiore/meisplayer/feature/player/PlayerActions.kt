package com.nessunafiore.meisplayer.feature.player

import com.nessunafiore.meisplayer.AppGraph
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.launch

/** Acciones compartidas por todas las pantallas (equivalente a features/player/trackActions.ts). */
object PlayerActions {
    /** Radio a partir de una canción. Si ya está sonando, sigue sin cortarse y solo cambia lo que viene después. */
    fun startRadio(graph: AppGraph, track: Track, onError: () -> Unit) {
        graph.scope.launch {
            val similar = graph.radio.similarTo(track)
            if (similar.isEmpty()) onError() else graph.player.playRadio(track, similar)
        }
    }

    fun shareLink(track: Track): String? = track.link ?: track.youtubeId?.let { "https://music.youtube.com/watch?v=$it" }
}
