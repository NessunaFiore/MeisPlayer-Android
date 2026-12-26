package com.nessunafiore.meisplayer.taste

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.toTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Cuenta una escucha a los 30 s o a la mitad, una vez por reproducción (misma regla que el escritorio). */
class ListenRecorder(private val player: Player, private val scope: CoroutineScope, private val onListen: (Track) -> Unit) : Player.Listener {
    private var recorded = false
    private var job: Job? = null

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        // Cambiar la cola sin cambiar de canción no es una escucha nueva.
        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED || player.currentPosition < 1_000) recorded = false
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        job?.cancel()
        // El reproductor solo se puede leer desde el hilo principal.
        if (isPlaying) job = scope.launch(Dispatchers.Main) { while (true) { check(); delay(2_000) } }
    }

    private fun check() {
        val half = player.duration.takeIf { it > 0 }?.div(2) ?: Long.MAX_VALUE
        if (recorded || player.currentPosition < minOf(half, 30_000)) return
        recorded = true
        player.currentMediaItem?.toTrack()?.let(onListen)
    }

    fun stop() { job?.cancel() }
}
