package com.nessunafiore.meisplayer.online

import com.nessunafiore.meisplayer.link.LinkTrack
import com.nessunafiore.meisplayer.link.LinkTrackFinder
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.player.RoomPlayer
import com.nessunafiore.meisplayer.player.Wanted
import com.nessunafiore.meisplayer.player.toTrack
import com.nessunafiore.meisplayer.streaming.Radio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** Mantiene el reproductor de acuerdo con la sala y avisa a la sala de lo que se toca aquí. */
class RoomSession(
    private val player: PlayerConnection, private val finder: LinkTrackFinder, private val radio: Radio,
    private val asks: Channel<Ask>, private val state: MutableStateFlow<OnlineState>, private val notify: (OnlineNotice) -> Unit,
) {
    private var mirror = Mirror()
    /** Canciones ya buscadas, por id de la sala. Null: no se encontró. */
    private val found = HashMap<String, Track?>()
    /** Hasta cuándo se espera la respuesta a un cambio de aquí. */
    private var waitUntil = 0L
    /** Canciones con las que empieza la sala; hasta que estén, no se toca lo que suena. */
    private var starting = 0
    /** Último elemento de la sala para el que ya se pidieron recomendaciones conjuntas. */
    private var extendedFor: String? = null
    private val outbox = ArrayDeque<Ask>()

    private fun clock() = System.nanoTime() / 1_000_000

    /** La sala nueva empieza con lo que suena aquí, sin cortarlo. */
    suspend fun bringQueue() = player.edit { p ->
        if (p.mediaItemCount == 0) return@edit
        val ids = RoomPlayer.ids(p)
        val start = (listOf(p.currentMediaItemIndex) + player.upcoming(p)).mapNotNull { i -> p.getMediaItemAt(i).toTrack()?.let { ids[i] to it } }
            .distinctBy { it.second.id }.take(STARTING)
        // La sala numera las canciones en orden de llegada.
        mirror = Mirror(start.mapIndexed { i, (local, _) -> "s${i + 1}" to local })
        start.forEachIndexed { i, (_, track) -> found["s${i + 1}"] = track; outbox += Ask.Add(LinkTrack.of(track), end = true) }
        starting = start.size
        // Cero es el minuto de una sala que aún no recibió el de aquí.
        val at = p.currentPosition.coerceAtLeast(1)
        outbox += if (p.playWhenReady) Ask.Seek(at) else Ask.Pause(at)
    }

    suspend fun talk(socket: RoomSocket, onHeard: () -> Unit) {
        waitUntil = 0
        var checked = clock()
        while (true) {
            while (outbox.isNotEmpty()) socket.say(outbox.removeFirst().toJson())
            val message = select<JSONObject?> {
                socket.messages.onReceive { it }
                asks.onReceive { outbox += it; null }
                @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
                onTimeout(WATCH_MS) { null }
            }
            if (message != null) { onHeard(); receive(message); continue }
            val changed = look()
            if (clock() >= waitUntil && (changed || clock() - checked > DRIFT_MS)) { checked = clock(); apply() }
        }
    }

    private suspend fun receive(o: JSONObject) {
        when (o.optString("t")) {
            "welcome" -> state.update { it.copy(me = o.getString("id"), host = o.optBoolean("host")) }
            "state" -> {
                val room = RoomState.fromJson(o)
                state.update { it.copy(room = room, connected = true, offset = System.currentTimeMillis() - room.now) }
                waitUntil = 0
                apply()
            }
            "refused" -> {
                waitUntil = 0
                // Los números ya no coinciden con los que se esperaban.
                if (starting > 0) { starting = 0; found.clear(); mirror = Mirror() }
                when (o.optString("why")) {
                    // Normal: otra persona pulsó lo mismo antes.
                    "late" -> Unit
                    "dup" -> notify(OnlineNotice.DUP)
                    "full" -> notify(OnlineNotice.QUEUE_FULL)
                    "fast" -> notify(OnlineNotice.FAST)
                    else -> notify(OnlineNotice.REFUSED)
                }
                apply()
            }
        }
    }

    /** Deja la cola de aquí como la de la sala. */
    private suspend fun apply() {
        val now = state.value
        val room = now.room ?: return
        if (starting > 0) {
            // Falta que lleguen todas y el minuto.
            if (room.queue.size < starting || (room.positionMs == 0L && room.playing)) return
            starting = 0
        }
        find(room)
        val known = mirror.items.toMap()
        val rows = room.queue.mapNotNull { item -> found[item.id]?.let { Triple(item.id, known[item.id], it) } }
        val current = rows.indexOfFirst { it.first == room.current }.takeIf { it >= 0 }
        mirror = player.edit { p ->
            // Donde no suena no hace falta mover el audio cada vez.
            val at = if (now.here) state.value.position() else p.currentPosition
            RoomPlayer.follow(p, Wanted(rows, current, at, room.playing && now.here), player.silenced)
            Mirror(rows.map { it.first }.zip(RoomPlayer.ids(p)), player.seen(p))
        }
        maybeExtend(room)
    }

    /** Cuando la sala llega a la última canción, el anfitrión mezcla recomendaciones de todos. */
    private suspend fun maybeExtend(room: RoomState) {
        if (!state.value.host || !room.playing) return
        val last = room.queue.lastOrNull() ?: return
        if (room.current != last.id || extendedFor == last.id) return
        extendedFor = last.id

        val seeds = ArrayList<String>()
        for (round in 0 until 3) {
            for (member in room.members) {
                val id = member.seeds.getOrNull(round) ?: continue
                if (id !in seeds) seeds += id
            }
        }
        last.track.videoId?.takeIf { it.length == 11 && it !in seeds }?.let { seeds += it }
        val picked = seeds.take(3)
        if (picked.isEmpty()) return

        val pools = ArrayList<List<Track>>()
        for (vid in picked) {
            val probe = Track.stream(vid, "", "", "", 0, null)
            val found = withTimeoutOrNull(6_000) { withContext(Dispatchers.IO) { radio.similarTo(probe) } }
            if (!found.isNullOrEmpty()) pools += found
        }
        if (pools.isEmpty()) return

        val seenIds = room.queue.mapNotNull { it.track.videoId }.toHashSet()
        val seenTitles = room.queue.map { it.track.title.trim().lowercase() }.toHashSet()
        val chosen = ArrayList<LinkTrack>()
        val maxLen = pools.maxOf { it.size }
        outer@ for (idx in 0 until maxLen) {
            for (pool in pools) {
                val track = pool.getOrNull(idx) ?: continue
                val vid = track.videoId?.takeIf { it.length == 11 } ?: continue
                val key = track.title.trim().lowercase()
                if (!seenIds.add(vid) || !seenTitles.add(key)) continue
                chosen += LinkTrack.of(track)
                if (chosen.size >= 8) break@outer
            }
        }
        if (chosen.isNotEmpty()) outbox += Ask.addAll(chosen, end = true)
    }

    /** Busca las canciones nuevas. Las que traen su id no necesitan red. */
    private suspend fun find(room: RoomState) {
        found.keys.retainAll(room.queue.map { it.id }.toSet())
        for (item in room.queue) if (item.id !in found) found[item.id] = withTimeoutOrNull(8_000) { finder.resolve(listOf(item.track)).firstOrNull() }
    }

    /** ¿Alguien tocó algo aquí? Devuelve si hay que volver a copiar la cola de la sala. */
    private suspend fun look(): Boolean {
        val now = state.value
        val room = now.room ?: return false
        if (starting > 0 || clock() < waitUntil) return false
        val (seen, tracks) = player.edit { p -> player.seen(p) to List(p.mediaItemCount) { p.getMediaItemAt(it).toTrack() } }
        val changes = mirror.changes(seen)
        if (changes.isEmpty()) return seen.ids != mirror.seen.ids
        if (changes.singleOrNull() == Change.Add(seen.current.orEmpty())) notify(OnlineNotice.ADDED)
        val from = room.current.orEmpty()
        val added = ArrayList<LinkTrack>()
        for (change in changes) {
            val ask = when (change) {
                is Change.Add -> { tracks.getOrNull(seen.ids.indexOf(change.local))?.let { added += LinkTrack.of(it) }; null }
                is Change.Remove -> Ask.Remove(change.id)
                is Change.Move -> Ask.Move(change.id, change.before)
                Change.Next -> Ask.Next(from)
                Change.Previous -> Ask.Previous(from)
                is Change.Jump -> Ask.Jump(change.id)
                // Aquí está en silencio: el botón vale para el que suena.
                Change.Play -> if (!now.here && room.playing) Ask.Pause(null) else Ask.Play()
                Change.Pause -> Ask.Pause(seen.positionMs)
                is Change.Seek -> Ask.Seek(change.positionMs)
            }
            if (ask != null) outbox += ask
        }
        outbox += Ask.addAll(added)
        waitUntil = clock() + ANSWER_MS
        return false
    }

    private companion object {
        const val WATCH_MS = 300L
        /** Cada cuánto se revisa que el minuto siga cerca del de la sala. */
        const val DRIFT_MS = 10_000L
        /** Lo más que se espera la respuesta a un cambio de aquí. */
        const val ANSWER_MS = 3_000L
        const val STARTING = 15
    }
}
