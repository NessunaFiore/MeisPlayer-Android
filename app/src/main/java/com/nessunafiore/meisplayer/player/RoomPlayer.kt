package com.nessunafiore.meisplayer.player

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.nessunafiore.meisplayer.model.Track
import kotlin.math.abs

/** Lo que se compara para saber si alguien tocó algo aquí. */
data class Seen(
    val ids: List<String> = emptyList(), val current: String? = null,
    /** Null si falló o si Android la calló (una llamada): no es una pausa del usuario. */
    val playing: Boolean? = null,
    /** Terminó la última de la cola. */
    val ended: Boolean = false, val seeks: Int = 0, val positionMs: Long = 0,
)

/** Cómo debe quedar el reproductor: id en la sala, id que ya tiene en la cola de aquí y canción. */
class Wanted(val items: List<Triple<String, String?, Track>>, val current: Int?, val positionMs: Long, val playing: Boolean)

/** Hace que el reproductor siga a una sala sin cortar lo que ya suena bien. Todo en el hilo principal. */
object RoomPlayer {
    /** Diferencia de minuto que no se corrige: un salto se oiría más que el desfase. */
    private const val DRIFT_MS = 2_500L

    private fun items(p: Player): List<MediaItem> = List(p.mediaItemCount, p::getMediaItemAt)

    /** Las que puso la sala llevan su id; las demás, el de la canción y cuántas veces se repite. */
    fun ids(p: Player): List<String> {
        val times = HashMap<String, Int>()
        return items(p).map { it.roomId() ?: "${it.mediaId}#${times.merge(it.mediaId, 1, Int::plus)}" }
    }

    fun seen(p: Player, silenced: Boolean, seeks: Int): Seen {
        val ids = ids(p)
        val ended = p.playbackState == Player.STATE_ENDED
        return Seen(ids, ids.getOrNull(p.currentMediaItemIndex), if (p.playerError != null || silenced) null else p.playWhenReady && !ended, ended, seeks, p.currentPosition.coerceAtLeast(0))
    }

    fun follow(p: Player, wanted: Wanted, silenced: Boolean) {
        if (p.shuffleModeEnabled) p.shuffleModeEnabled = false
        if (p.repeatMode != Player.REPEAT_MODE_OFF) p.repeatMode = Player.REPEAT_MODE_OFF
        val before = ids(p)
        val playing = before.getOrNull(p.currentMediaItemIndex)
        val current = wanted.current
        val keep = current?.let { wanted.items[it].second }?.takeIf(before::contains)
        if (keep == null) {
            p.setMediaItems(wanted.items.map { (room, _, track) -> track.toMediaItem(room) }, current ?: 0, if (current == null) 0 else wanted.positionMs)
        } else {
            // Primero se elige la actual: quitar la que suena haría saltar a otra.
            if (keep != playing) p.seekTo(before.indexOf(keep), wanted.positionMs)
            arrange(p, before, wanted)
        }
        if (current == null) { p.pause(); return }
        if (p.playbackState == Player.STATE_IDLE && p.playerError == null) p.prepare()
        val same = keep != null && keep == playing
        if (same) correct(p, wanted)
        if (wanted.playing != p.playWhenReady && !(wanted.playing && silenced)) { if (wanted.playing) p.play() else p.pause() }
    }

    private fun arrange(p: Player, before: List<String>, wanted: Wanted) {
        val kept = wanted.items.mapNotNull { it.second }.toSet()
        val line = before.toMutableList()
        for (i in line.indices.reversed()) if (line[i] !in kept) { p.removeMediaItem(i); line.removeAt(i) }
        wanted.items.forEachIndexed { i, (room, local, track) ->
            val at = if (local == null) -1 else line.indexOf(local)
            when {
                at < 0 -> { p.addMediaItem(i, track.toMediaItem(room)); line.add(i, room) }
                at != i -> { p.moveMediaItem(at, i); line.add(i, line.removeAt(at)) }
            }
        }
    }

    private fun correct(p: Player, wanted: Wanted) {
        // Si ya habría terminado, se deja acabar para que la sala pase a la siguiente.
        val end = p.duration.takeIf { it != C.TIME_UNSET }?.minus(1_500)?.coerceAtLeast(0) ?: Long.MAX_VALUE
        val at = wanted.positionMs.coerceAtMost(end)
        val again = p.playbackState == Player.STATE_ENDED && wanted.playing
        if (again || (p.playbackState != Player.STATE_BUFFERING && abs(p.currentPosition - at) > DRIFT_MS)) p.seekTo(at)
    }
}
