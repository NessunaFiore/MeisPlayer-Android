package com.nessunafiore.meisplayer.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.nessunafiore.meisplayer.AppGraph
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.link.LinkTrack
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.online.Ask
import com.nessunafiore.meisplayer.online.OnlineParty
import com.nessunafiore.meisplayer.online.RoomState
import com.nessunafiore.meisplayer.party.PartyQueue
import com.nessunafiore.meisplayer.party.PartyState
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.player.PlayerUi

/** Quién puso una canción en la party. */
data class AddedBy(val name: String, val photo: String?)

data class QueueEntry(
    val key: String, val title: String, val artist: String, val cover: String?,
    /** La canción tal como está aquí; null si esta app no la encontró. */
    val track: Track?, val by: AddedBy? = null,
)

/** La cola que se ve, desde la que suena: la de aquí o, en una party online, la de todos. */
interface QueueView {
    val entries: List<QueueEntry>
    /** En aleatorio no hay un orden que cambiar. */
    val movable: Boolean
    fun jump(entry: QueueEntry)
    fun move(key: String, to: Int)
    fun remove(entry: QueueEntry)
}

private class LocalQueue(private val ui: PlayerUi, private val player: PlayerConnection, party: PartyState) : QueueView {
    private val indexes = if (ui.current == null) emptyList() else (listOf(ui.index) + ui.next).filter { it in ui.queue.indices }
    private val keys = PartyQueue.ids(indexes.map { ui.queue[it].id })
    override val entries = indexes.mapIndexed { i, index ->
        val t = ui.queue[index]
        QueueEntry(keys[i], t.title, t.artist, t.coverUrl, t, if (party.url == null) null else party.by[t.id]?.let { AddedBy(it, null) })
    }
    override val movable = !ui.shuffle
    private fun index(key: String) = indexes.getOrNull(keys.indexOf(key))
    override fun jump(entry: QueueEntry) { index(entry.key)?.let(player::jumpTo) }
    override fun move(key: String, to: Int) { index(key)?.let { player.move(it, indexes[to]) } }
    override fun remove(entry: QueueEntry) { index(entry.key)?.let(player::removeAt) }
}

private class RoomQueue(room: RoomState, here: List<Track>, private val online: OnlineParty) : QueueView {
    private val items = room.queue.drop(room.queue.indexOfFirst { it.id == room.current }.coerceAtLeast(0))
    override val entries = items.map { item ->
        val found = here.firstOrNull { same(it, item.track) }
        QueueEntry(item.id, item.track.title, item.track.artist, item.track.coverUrl, found, AddedBy(item.by.name, item.by.photo))
    }
    override val movable = room.current != null
    override fun jump(entry: QueueEntry) = online.ask(Ask.Jump(entry.key))
    override fun move(key: String, to: Int) = online.ask(Ask.Move(key, items.filter { it.id != key }.getOrNull(to)?.id))
    override fun remove(entry: QueueEntry) = online.ask(Ask.Remove(entry.key))

    private fun same(t: Track, wanted: LinkTrack) = if (wanted.videoId != null && t.youtubeId != null) t.youtubeId == wanted.videoId else t.title == wanted.title
}

@Composable
fun queueView(g: AppGraph = LocalGraph.current): QueueView {
    val ui by g.player.ui.collectAsState()
    val party by g.party.state.collectAsState()
    val room = g.online.state.collectAsState().value.takeIf { it.code != null }?.room
    return if (room != null) RoomQueue(room, ui.queue, g.online) else LocalQueue(ui, g.player, party)
}
