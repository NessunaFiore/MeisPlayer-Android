package com.nessunafiore.meisplayer.player

import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.nessunafiore.meisplayer.streaming.StreamException
import com.nessunafiore.meisplayer.streaming.isOffline
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Connection { OK, RETRYING, LOST }

/**
 * Cortes de internet al reproducir: se reintenta solo, cada vez más espaciado, sin que el reproductor
 * llegue a detenerse. [state] dice a la interfaz si se está reintentando o si ya se dejó de insistir.
 */
class ConnectionWatch {
    private val _state = MutableStateFlow(Connection.OK)
    val state: StateFlow<Connection> = _state.asStateFlow()

    /** Milisegundos hasta el próximo intento tras [failures] fallos seguidos; null si toca rendirse. */
    fun nextDelay(failures: Int): Long? = WAITS_MS.getOrNull(failures - 1)

    fun policy(): LoadErrorHandlingPolicy = object : DefaultLoadErrorHandlingPolicy() {
        override fun getMinimumLoadableRetryCount(dataType: Int) = WAITS_MS.size

        override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            val error = info.exception
            if (isOffline(error)) {
                val wait = nextDelay(info.errorCount) ?: return C.TIME_UNSET
                _state.value = Connection.RETRYING
                return wait
            }
            // Si ya se probaron todos los métodos, repetirlos enteros solo alarga la espera.
            val answered = generateSequence<Throwable>(error) { it.cause }.take(8).any { it is StreamException }
            return if (answered || info.errorCount > USUAL_RETRIES) C.TIME_UNSET else super.getRetryDelayMsFor(info)
        }
    }

    /**
     * La siguiente canción se prepara antes de sonar y pudo agotar sus intentos entonces: al llegar a ella
     * se le da otra ronda, una sola vez. Si no es un corte de red, salta a la siguiente (máximo 3 seguidas).
     */
    fun listener(player: Player, inRoom: () -> Boolean = { false }): Player.Listener = object : Player.Listener {
        private var retried: String? = null
        private var errorSkips = 0

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) { retried = null; errorSkips = 0; _state.value = Connection.OK }
        }

        override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) errorSkips = 0
        }

        override fun onPlayerError(error: PlaybackException) {
            val id = player.currentMediaItem?.mediaId
            if (!isOffline(error)) {
                _state.value = Connection.OK
                val canSkip = player.playWhenReady &&
                    !inRoom() &&
                    player.repeatMode != Player.REPEAT_MODE_ONE &&
                    player.hasNextMediaItem() &&
                    errorSkips < MAX_ERROR_SKIPS
                if (canSkip) {
                    errorSkips++
                    player.seekToNextMediaItem()
                    player.prepare()
                    player.play()
                }
                return
            }
            if (player.playWhenReady && id != null && id != retried) {
                retried = id
                player.prepare()
            } else {
                retried = null
                _state.value = Connection.LOST
            }
        }
    }

    private companion object {
        val WAITS_MS = listOf(2_000L, 4_000L, 8_000L, 15_000L, 20_000L)
        const val USUAL_RETRIES = 3
        const val MAX_ERROR_SKIPS = 3
    }
}
