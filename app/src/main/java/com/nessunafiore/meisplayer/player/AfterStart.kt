package com.nessunafiore.meisplayer.player

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * La canción va primero y sola: la cola automática espera a que lleve unos segundos sonando, y se
 * detiene en cuanto se elige otra o la actual vuelve a cargar.
 */
class AfterStart(private val player: Player, private val scope: CoroutineScope, private val queue: AutoQueue) : Player.Listener {
    private var job: Job? = null

    override fun onIsPlayingChanged(isPlaying: Boolean) = restart()
    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        queue.reset(); restart()
    }
    override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
        if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED && job?.isActive != true) restart()
    }
    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = restart()

    private fun restart() {
        job?.cancel()
        if (!player.isPlaying) return
        job = scope.launch(Dispatchers.Main) {
            delay(SETTLE_MS)
            queue.extend()
        }
    }

    fun stop() { job?.cancel() }

    private companion object { const val SETTLE_MS = 3_000L }
}
