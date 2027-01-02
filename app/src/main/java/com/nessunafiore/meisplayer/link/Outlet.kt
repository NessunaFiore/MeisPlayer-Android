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
    /** Última vez que se le pidió callarse a la PC. */
    val hushed: Long = -HUSH_MS,
) {
    enum class Quiet { HERE, THERE }

    /**
     * El estado siguiente y a quién hay que callar. [pc]: lo que tiene puesto, o nulo sin conexión.
     * [sounded] y [mine]: cuándo sonaron por última vez la PC y este teléfono.
     */
    fun next(playing: Boolean, pc: Playback?, now: Long, sounded: Long = 0, mine: Long = 0): Pair<Place, Quiet?> {
        val remote = pc != null && pc.sounds
        // Recién callada, la PC aún puede contar que sonaba.
        val quiet = if (!playing || !remote) null else if (!there && now - hushed > HUSH_MS) Quiet.HERE else if (!here || !there) Quiet.THERE else null
        val there = when {
            playing -> false
            remote -> true
            pc?.track == null -> false
            // En silencio, sigue donde sonó por última vez.
            else -> sounded > mine
        }
        return Place(there, playing, remote, if (quiet == Quiet.THERE) now else hushed) to quiet
    }

    companion object {
        const val HUSH_MS = 2_000L
    }
}

/** Cuándo se pausó la PC desde este teléfono: mientras dure, al reanudar sigue sonando en ella. */
data class Held(val at: Long? = null) {
    fun holds(now: Long) = at != null && now - at in 0 until HELD_MS

    /** Volvió a sonar algo. Justo tras la pausa, la PC aún puede contar que sonaba. */
    fun after(here: Boolean, there: Boolean, now: Long) = if (at != null && (here || there && now - at > SETTLE_MS)) Held() else this

    companion object {
        const val HELD_MS = 3 * 60 * 60_000L
        const val SETTLE_MS = 3_000L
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
    private var held = Held()
    private var place = link.state.value.let { Place(away = it.holding) }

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
        val now = System.currentTimeMillis()
        held = held.after(playing, known && pc.playback.sounds, now)
        if (playing || place.here) link.heardHere(now, ended = !playing)
        val (next, quiet) = place.next(playing, pc.playback.takeIf { known }, now, pc.sounded, link.mine)
        place = next
        _away.value = next.away
        link.remember(next.away)
        when (quiet) {
            Place.Quiet.HERE -> player.pause()
            Place.Quiet.THERE -> link.command(Action.PAUSE)
            null -> Unit
        }
    }

    /** En pausa allí, lo que se elige aquí suena aquí. */
    override fun play(tracks: List<Track>): Boolean = (_away.value && link.state.value.playback.sounds).also { if (it) link.playThere(tracks) }
    override fun enqueue(tracks: List<Track>): Boolean = _away.value.also { if (it) link.enqueueThere(tracks) }

    private fun act(action: Action, value: Double? = null, here: () -> Unit) { if (_away.value) ask(action, value) else here() }

    /** Con la música en la PC. Si está en pausa y se pide que suene, sigue en este teléfono, salvo que se pausara desde aquí. */
    fun ask(action: Action, value: Double? = null) {
        val from = if (link.state.value.playback.sounds) null else Wanted.by(action, value)
        val now = System.currentTimeMillis()
        if (from == null) {
            if (action == Action.PAUSE) held = Held(now)
            link.command(action, value)
        } else if (held.holds(now)) {
            val play = Message.Command(Action.PLAY, null)
            link.bring(from, if (action == Action.PLAY) listOf(play) else listOf(Message.Command(action, value), play))
        } else link.bring(from)
    }

    fun toggle() {
        act(if (link.state.value.playback.sounds) Action.PAUSE else Action.PLAY) { player.toggle() }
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
