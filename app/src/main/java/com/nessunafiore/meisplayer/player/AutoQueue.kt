package com.nessunafiore.meisplayer.player

import androidx.media3.common.Player
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.streaming.Radio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Si suena la última canción de la cola, añade detrás otras parecidas para que la música no se corte. Hilo principal. */
class AutoQueue(private val player: Player, private val radio: Radio, private val settings: SettingsStore, private val inRoom: () -> Boolean) {
    /** Canción que ya tiene continuación: vaciar la cola a mano no la vuelve a llenar. */
    var asked: String? = null
        private set

    fun reset() { asked = null }

    private fun isLast() = !player.hasNextMediaItem() && player.repeatMode == Player.REPEAT_MODE_OFF

    suspend fun extend() {
        val item = player.currentMediaItem ?: return
        if (!settings.value.autoplay || inRoom() || !isLast() || asked == item.mediaId) return
        val track = item.toTrack() ?: return
        val found = withContext(Dispatchers.Default) { radio.similarTo(track) }
        if (player.currentMediaItem?.mediaId != item.mediaId || !isLast()) return
        asked = item.mediaId
        player.addMediaItems(found.filter { it.id != track.id }.distinctBy { it.id }.take(SIZE).map { it.toMediaItem() })
    }

    private companion object { const val SIZE = 30 }
}
