package com.nessunafiore.meisplayer.link

import com.nessunafiore.meisplayer.model.RepeatMode
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.Elsewhere
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.player.PlayerUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** En qué dispositivo está la música. Nunca en los dos: al empezar en uno, el otro se calla. */
data class Place(
    /** Está en la PC: se muestra y se controla lo de allí. */
    val away: Boolean = false,
    val here: Boolean = false, val there: Boolean = false,
    /** Última vez que sonó en la PC, y que se le pidió callarse. */
    val heard: Long = 0, val hushed: Long = -HUSH_MS,
) {
    enum class Quiet { HERE, THERE }

    /** El estado siguiente y a quién hay que callar. [pc]: lo que tiene puesto, o nulo sin conexión. */
    fun next(playing: Boolean, pc: Playback?, now: Long): Pair<Place, Quiet?> {
        val remote = pc != null && (pc.playing || pc.loading)
        val last = if (remote) now else heard
        // Recién callada, la PC aún puede contar que sonaba.
        val quiet = if (!playing || !remote) null else if (!there && now - hushed > HUSH_MS) Quiet.HERE else if (!here || !there) Quiet.THERE else null
        val there = when {
            playing -> false
            remote -> true
            pc?.track == null -> false
            // En pausa se recuerda un rato; después, lo que se elija suena aquí.
            else -> away && now - last < REMEMBER_MS
        }
        return Place(there, playing, remote, last, if (quiet == Quiet.THERE) now else hushed) to quiet
    }

    companion object {
        const val HUSH_MS = 2_000L
        const val REMEMBER_MS = 5 * 60_000L
    }
}

/** El único reproductor que ven las pantallas: el de este teléfono o, si la música está en la PC, el de allí. */
class Outlet(
    private val scope: CoroutineScope, private val player: PlayerConnection, private val link: LinkRepository,
    /** En una party la música la llevan entre todos. */
    private val sharing: () -> Boolean,
) : Elsewhere {
    private val _away = MutableStateFlow(link.state.value.holding)
    val away: StateFlow<Boolean> = _away.asStateFlow()
    val ui: StateFlow<PlayerUi> = combine(player.ui, link.state, _away) { here, pc, away -> if (away) shown(pc) else here }
        .stateIn(scope, SharingStarted.Eagerly, player.ui.value)
    private val _position = MutableStateFlow(0L)
    val position: StateFlow<Long> = _position.asStateFlow()
    private var place = link.state.value.let { Place(away = it.holding, heard = it.at) }

    init {
        player.elsewhere = this
        val clock = flow { while (true) { emit(Unit); delay(15_000) } }
        scope.launch { combine(player.ui, link.state, clock) { here, pc, _ -> here to pc }.collect { (here, pc) -> review(here, pc) } }
        scope.launch {
            _away.collectLatest { away ->
                if (!away) player.position.collect { _position.value = it }
                else link.state.collectLatest { pc -> while (true) { _position.value = position(pc); if (!pc.playback.playing) break; delay(250) } }
            }
        }
    }

    private fun review(here: PlayerUi, pc: LinkState) {
        if (sharing() || pc.playback.party != null) { place = Place(); _away.value = false; link.remember(false); return }
        val playing = here.isPlaying || here.loading
        // Lo recordado no calla a este teléfono: puede haber cambiado.
        val known = if (pc.holding) !playing else pc.online
        val (next, quiet) = place.next(playing, pc.playback.takeIf { known }, System.currentTimeMillis())
        place = next
        _away.value = next.away
        link.remember(next.away)
        when (quiet) {
            Place.Quiet.HERE -> player.pause()
            Place.Quiet.THERE -> link.command(Action.PAUSE)
            null -> Unit
        }
    }

    override fun play(tracks: List<Track>): Boolean = _away.value.also { if (it) link.playThere(tracks) }
    override fun enqueue(tracks: List<Track>): Boolean = _away.value.also { if (it) link.enqueueThere(tracks) }

    private fun act(action: Action, value: Double? = null, here: () -> Unit) { if (_away.value) link.command(action, value) else here() }

    fun toggle() {
        val p = link.state.value.playback
        act(if (p.playing || p.loading) Action.PAUSE else Action.PLAY) { player.toggle() }
    }
    fun next() = act(Action.NEXT) { player.next() }
    fun previous() = act(Action.PREVIOUS) { player.previous() }
    fun previousTrack() = act(Action.PREVIOUS) { player.previousTrack() }
    fun seekTo(ms: Long) = act(Action.SEEK, ms.toDouble()) { player.seekTo(ms) }
    fun setShuffle(on: Boolean) = act(Action.SHUFFLE) { player.setShuffle(on) }
    fun cycleRepeat() = act(Action.REPEAT) { player.cycleRepeat() }

    companion object {
        fun position(pc: LinkState, now: Long = System.currentTimeMillis()): Long {
            val p = pc.playback
            val at = p.positionMs + if (p.playing) now - pc.at else 0
            return if (p.durationMs > 0) at.coerceIn(0, p.durationMs) else at
        }

        fun shown(pc: LinkState): PlayerUi {
            val p = pc.playback
            val queue = listOfNotNull(p.track).plus(pc.upcoming).map { it.shown() }
            return PlayerUi(
                current = queue.firstOrNull(), queue = queue, index = 0, next = (1..queue.lastIndex).toList(),
                isPlaying = p.playing, loading = p.loading, durationMs = p.durationMs, shuffle = p.shuffle,
                repeat = when (p.repeat) { "all" -> RepeatMode.ALL; "one" -> RepeatMode.ONE; else -> RepeatMode.OFF },
            )
        }
    }
}
