package com.nessunafiore.meisplayer.player

import androidx.media3.common.Player
import com.nessunafiore.meisplayer.streaming.Radio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * La música no se corta: propone canciones parecidas a la última de la cola y, cuando esta suena, las pone detrás.
 * Si la cola se repite no se usan. Hilo principal.
 */
class AutoQueue(private val player: Player, private val radio: Radio, private val suggestions: Suggestions, private val inRoom: () -> Boolean) {
    /** Quitarlas del reproductor avisa una a una: mientras tanto no se revisan. */
    private var leaving = false
    private val now get() = suggestions.value
    private fun idAt(index: Int) = player.getMediaItemAt(index).mediaId
    private fun last(): Int? = if (player.mediaItemCount == 0) null else upcomingIndexes(player).lastOrNull() ?: player.currentMediaItemIndex
    private fun places() = now.places(upcomingIndexes(player), ::idAt)

    suspend fun extend() {
        if (inRoom()) return suggestions.clear()
        if (player.repeatMode != Player.REPEAT_MODE_OFF) return
        if (!now.waiting) {
            val item = player.getMediaItemAt(last() ?: return)
            if (item.mediaId != now.seed) {
                val track = item.toTrack() ?: return
                val found = withContext(Dispatchers.Default) { radio.similarTo(track) }
                if (inRoom() || last()?.let(::idAt) != item.mediaId) return
                suggestions.set(Suggested.pick(found, (0 until player.mediaItemCount).mapTo(HashSet(), ::idAt), item.mediaId))
            }
        }
        join()
    }

    /** Suena la última: las propuestas pasan a esperar detrás de ella. */
    fun join() {
        if (now.waiting || now.tracks.isEmpty() || last() != player.currentMediaItemIndex || player.repeatMode != Player.REPEAT_MODE_OFF) return
        suggestions.set(now.copy(waiting = true))
        player.addMediaItems(now.tracks.map { it.toMediaItem() })
    }

    /** Dejan de esperar en el reproductor, pero se siguen proponiendo. */
    fun leave() {
        val places = places().values.sortedDescending()
        if (!now.waiting) return
        suggestions.set(now.copy(waiting = false))
        leaving = true
        places.forEach(player::removeMediaItem)
        leaving = false
    }

    /** Cambió la canción: si es una de las propuestas, todas forman ya parte de la cola. */
    fun moved() {
        val playing = player.currentMediaItem?.mediaId
        if (now.tracks.isEmpty() || (now.waiting && now.tracks.any { it.id == playing })) suggestions.clear()
        join()
    }

    /** Cambió la cola: lo que se quitó o ya se añadió a mano deja de proponerse. */
    fun review() {
        if (leaving) return
        if (player.mediaItemCount == 0) return suggestions.clear()
        if (now.tracks.isEmpty() || (now.again && !now.waiting)) return
        val ids = if (now.waiting) places().keys else (0 until player.mediaItemCount).mapTo(HashSet(), ::idAt)
        val left = now.tracks.filter { (it.id in ids) == now.waiting }
        if (left.size != now.tracks.size) suggestions.set(now.copy(tracks = left))
    }
}
