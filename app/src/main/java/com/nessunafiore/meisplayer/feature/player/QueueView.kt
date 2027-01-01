package com.nessunafiore.meisplayer.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.nessunafiore.meisplayer.link.Action
import com.nessunafiore.meisplayer.link.LinkRepository
import com.nessunafiore.meisplayer.link.LinkTrack
import com.nessunafiore.meisplayer.model.RepeatMode
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.online.Ask
import com.nessunafiore.meisplayer.online.OnlineParty
import com.nessunafiore.meisplayer.online.RoomState
import com.nessunafiore.meisplayer.party.PartyQueue
import com.nessunafiore.meisplayer.party.PartyState
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.player.PlayerUi
import com.nessunafiore.meisplayer.player.Suggested

/** Quién puso una canción en la party. */
data class AddedBy(val name: String, val photo: String?)

data class QueueEntry(
    val key: String, val title: String, val artist: String, val cover: String?,
    /** La canción tal como está aquí; null si esta app no la encontró. */
    val track: Track?, val by: AddedBy? = null,
)

/** La cola que se ve, con lo ya escuchado: la de aquí o, en una party online, la de todos. */
interface QueueView {
    val entries: List<QueueEntry>
    /** Lugar de la que suena; delante va lo escuchado. */
    val playing: Int
    /** Lo que sonará al terminar la cola. */
    val suggested: List<QueueEntry> get() = emptyList()
    /** En aleatorio no hay un orden que cambiar. */
    val movable: Boolean
    fun jump(entry: QueueEntry)
    fun move(key: String, to: Int)
    fun remove(entry: QueueEntry)
    fun playSuggested(entry: QueueEntry) {}
    fun removeSuggested(entry: QueueEntry) {}
}

/** Posiciones de la cola en el orden en que suena, sin las propuestas que esperan detrás. */
internal fun lineUp(ui: PlayerUi, suggested: Suggested): List<Int> {
    if (ui.current == null) return emptyList()
    val apart = suggested.places(ui.next) { ui.queue.getOrNull(it)?.id }.values.toSet()
    return (ui.played + ui.index + ui.next.filter { it !in apart }).filter { it in ui.queue.indices }
}

internal class LocalQueue(private val ui: PlayerUi, proposed: Suggested, private val player: PlayerConnection, party: PartyState) : QueueView {
    private val indexes = lineUp(ui, proposed)
    private val keys = PartyQueue.ids(indexes.map { ui.queue[it].id })
    override val entries = indexes.mapIndexed { i, index ->
        val t = ui.queue[index]
        QueueEntry(keys[i], t.title, t.artist, t.coverUrl, t, if (party.url == null) null else party.by[t.id]?.let { AddedBy(it, null) })
    }
    override val playing = indexes.indexOf(ui.index)
    /** Si se repite no se muestran: la cola vuelve a empezar. */
    override val suggested = if (ui.repeat != RepeatMode.OFF || indexes.isEmpty()) emptyList() else proposed.tracks.map { QueueEntry("s:${it.id}", it.title, it.artist, it.coverUrl, it) }
    override val movable = !ui.shuffle
    private fun index(key: String) = indexes.getOrNull(keys.indexOf(key))
    override fun jump(entry: QueueEntry) { index(entry.key)?.let(player::jumpTo) }
    override fun move(key: String, to: Int) { index(key)?.let { player.move(it, indexes[to]) } }
    override fun remove(entry: QueueEntry) { index(entry.key)?.let(player::removeAt) }
    override fun playSuggested(entry: QueueEntry) { entry.track?.let { player.playSuggested(it.id) } }
    override fun removeSuggested(entry: QueueEntry) { entry.track?.let { player.removeSuggested(it.id) } }
}

/** La de la PC, cuando la música está allí. */
internal class AwayQueue(ui: PlayerUi, private val link: LinkRepository) : QueueView {
    override val entries = ui.queue.mapIndexed { i, t -> QueueEntry("pc:$i:${t.id}", t.title, t.artist, t.coverUrl, t.takeUnless { it.id.startsWith(LinkTrack.AWAY) }) }
    override val playing = if (entries.isEmpty()) -1 else 0
    override val movable = false
    private fun ask(action: Action, entry: QueueEntry) {
        val place = entries.indexOf(entry) - 1
        if (place >= 0) link.command(action, place.toDouble())
    }
    override fun jump(entry: QueueEntry) = ask(Action.JUMP, entry)
    override fun move(key: String, to: Int) = Unit
    override fun remove(entry: QueueEntry) = ask(Action.REMOVE, entry)
}

internal class RoomQueue(room: RoomState, here: List<Track>, private val online: OnlineParty) : QueueView {
    private val items = room.queue
    override val playing = items.indexOfFirst { it.id == room.current }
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
fun queueView(vm: QueueViewModel = queueViewModel()): QueueView {
    val ui by vm.ui.collectAsState()
    val suggested by vm.suggested.collectAsState()
    val home by vm.home.collectAsState()
    val room by vm.room.collectAsState()
    val away by vm.away.collectAsState()
    return vm.view(ui, suggested, home, room, away)
}
