package com.nessunafiore.meisplayer.party

import androidx.media3.common.Player
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.toMediaItem
import com.nessunafiore.meisplayer.player.upcomingIndexes

/** Motivo que la página de los invitados sabe explicar. */
enum class Refusal(val id: String) { DUPLICATED("dup"), FULL("full"), SHUFFLED("shuffle"), MISSING("missing") }

/** Cambios de cola que piden los invitados. Solo tocan lo que aún no suena. Hilo principal. */
object PartyQueue {
    private const val LIMIT = 200

    /** Las repetidas llevan un número detrás para distinguirlas. */
    fun ids(tracks: List<String>): List<String> {
        val times = HashMap<String, Int>()
        return tracks.map { id -> val n = times.merge(id, 1, Int::plus)!!; if (n == 1) id else "$id#$n" }
    }

    /** Detrás de lo que ya pidieron los invitados y delante del resto; [waiting] va en orden de cola. */
    fun place(current: Int, waiting: List<Pair<Int, String>>, theirs: Set<String>): Int =
        (waiting.lastOrNull { it.second in theirs }?.first ?: current) + 1

    private fun waiting(p: Player) = upcomingIndexes(p).map { it to p.getMediaItemAt(it).mediaId }

    fun add(p: Player, track: Track, theirs: Set<String>): Refusal? {
        val waiting = waiting(p)
        val ended = p.playbackState == Player.STATE_ENDED
        if (waiting.any { it.second == track.id } || (!ended && p.currentMediaItem?.mediaId == track.id)) return Refusal.DUPLICATED
        if (waiting.size >= LIMIT) return Refusal.FULL
        val at = if (p.mediaItemCount == 0) 0 else place(p.currentMediaItemIndex, waiting.sortedBy { it.first }, theirs)
        val empty = p.mediaItemCount == 0
        p.addMediaItem(at, track.toMediaItem())
        if (p.playbackState == Player.STATE_IDLE) p.prepare()
        if (ended) p.seekTo(at, 0)
        if (ended || empty) p.play()
        return null
    }

    private fun index(waiting: List<Pair<Int, String>>, id: String) = ids(waiting.map { it.second }).indexOf(id).takeIf { it >= 0 }?.let { waiting[it].first }

    /** La pone justo antes de [before], o al final. */
    fun move(p: Player, id: String, before: String?): Refusal? {
        if (p.shuffleModeEnabled) return Refusal.SHUFFLED
        val waiting = waiting(p)
        val from = index(waiting, id) ?: return Refusal.MISSING
        val to = if (before == null) p.mediaItemCount else index(waiting, before) ?: return Refusal.MISSING
        p.moveMediaItem(from, if (from < to) to - 1 else to)
        return null
    }

    fun remove(p: Player, id: String): Refusal? {
        p.removeMediaItem(index(waiting(p), id) ?: return Refusal.MISSING)
        return null
    }
}
