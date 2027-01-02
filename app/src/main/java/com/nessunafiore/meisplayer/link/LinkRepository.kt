package com.nessunafiore.meisplayer.link

import android.content.Context
import android.media.AudioManager
import android.os.Build
import com.nessunafiore.meisplayer.core.security.SecretVault
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.PlayerConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

data class LinkState(
    val pcName: String? = null, val online: Boolean = false,
    val playback: Playback = Playback(), val upcoming: List<LinkTrack> = emptyList(),
    /** Momento en que llegó [playback]: la pantalla calcula desde ahí por dónde va. */
    val at: Long = 0,
    /** Sin conexión por un momento: [playback] es lo último que se supo. */
    val holding: Boolean = false,
    /** Última vez que sonó la PC. */
    val sounded: Long = 0,
) {
    val paired get() = pcName != null

    /** Pasar de canción en pausa se ve enseguida, sin que empiece a sonar. */
    fun passed(forward: Boolean): LinkState {
        if (playback.sounds || playback.track == null) return this
        if (!forward) return copy(playback = playback.copy(positionMs = 0))
        val track = upcoming.firstOrNull() ?: return this
        return copy(playback = playback.copy(track = track, positionMs = 0, durationMs = track.durationMs), upcoming = upcoming.drop(1))
    }

    /** Lo que acaba de contar la PC. Las versiones anteriores a la 6.4.2 no dicen cuánto llevan calladas. */
    fun hear(p: Playback, now: Long) = copy(
        playback = p, at = now, holding = false,
        sounded = if (p.sounds) now else p.idleMs?.let { now - it } ?: if (playback.sounds) now else sounded,
    )
}

/** Vínculo con la PC: mantiene la conexión, cuenta lo que suena aquí y obedece lo que se pide desde allí. */
class LinkRepository(
    context: Context, private val scope: CoroutineScope, private val vault: SecretVault,
    private val player: PlayerConnection, private val finder: LinkTrackFinder,
    /** Dirección de la party abierta aquí. */
    private val party: () -> String?,
    private val lists: ListSync,
    /** Con un tema personalizado no se conecta. */
    private val closed: () -> Boolean = { false },
    private val onWrappedSync: (Int, Int, List<WrappedSyncItem>) -> Unit = { _, _, _ -> },
    private val onMailbox: (String) -> Unit = {},
    /** La PC se fue o ya no conoce este teléfono. */
    private val onLost: () -> Unit = {},
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val last = LastPlayback(context)
    private val _state = MutableStateFlow(last.load())
    val state: StateFlow<LinkState> = _state.asStateFlow()
    private val _refused = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** La PC no encontró lo que se le pasó. */
    val refused: SharedFlow<Unit> = _refused
    private val _openWrapped = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    /** La PC pidió abrir Wrapped en el teléfono. */
    val openWrapped: SharedFlow<Int> = _openWrapped
    private var job: Job? = null
    private var hold: Job? = null
    @Volatile private var session: LinkTransport? = null
    /** Lo último que se pasó a la PC sonaba aquí: si no lo encuentra, se sigue aquí. */
    @Volatile private var handed = false
    private var taking: Job? = null
    /** Lo que se pidió seguir aquí, hasta que llega. */
    @Volatile private var wanted: Wanted? = null
    /** Cuándo se dejó de esperar a la PC. */
    @Volatile private var gaveUp = 0L
    /** La música está en la PC. */
    @Volatile private var away = _state.value.holding
    /** Última vez que sonó este teléfono. */
    @Volatile var mine = last.here(); private set
    private var mineSaved = mine
    /** Al volver a la app se reintenta enseguida. */
    private val wake = Channel<Unit>(Channel.CONFLATED)

    init {
        if (closed()) _state.value = LinkState() else { if (_state.value.holding) holdOn(); resume() }
    }

    /** Da un margen para conectar; si no llega, deja de mostrarse lo de la PC. */
    private fun holdOn() {
        hold?.cancel()
        hold = scope.launch {
            delay(HOLD_MS)
            // Se apagó en pausa: aquí queda lo mismo, listo para seguir.
            val kept = _state.value
            if (kept.holding && away && !kept.playback.sounds) withTimeoutOrNull(HOLD_MS) { left(kept, false)?.let { take(null, it) } }
            _state.update { if (it.holding) it.copy(playback = Playback(), upcoming = emptyList(), holding = false) else it }
        }
    }

    /** [away]: la música está en la PC y hay que recordarlo si se cierra la app. */
    fun remember(away: Boolean) {
        this.away = away
        val now = _state.value
        if (!away) last.clear() else if (!now.holding) last.save(now)
    }

    /** Suena este teléfono, o acaba de quedarse con la música. */
    fun heardHere(now: Long = System.currentTimeMillis(), ended: Boolean = false) {
        mine = now
        if (ended || now - mineSaved > 10_000) { last.saveHere(now); mineSaved = now }
    }

    fun wakeUp() { wake.trySend(Unit) }

    suspend fun discover(): List<FoundPc> = withContext(Dispatchers.IO) { runCatching { LinkHttp.discover() }.getOrDefault(emptyList()) }

    /** Dirección escrita a mano, con o sin puerto. */
    suspend fun at(address: String): FoundPc = withContext(Dispatchers.IO) {
        LinkHttp.info(address.substringBefore(':').trim(), address.substringAfter(':', "").trim().toIntOrNull() ?: LinkHttp.PORT)
    }

    suspend fun pair(pc: FoundPc, code: String) {
        val phone = Build.MODEL ?: "Android"
        val linked = withContext(Dispatchers.IO) {
            val lan = runCatching { LinkedPc.pair(pc, code, phone) }
            val got = lan.getOrElse { err ->
                if (err is LinkRejected) throw err
                LinkRelay.pair(code, phone)
            }
            got.also { it.save(vault) }
        }
        keep(linked)
    }

    /** Vincula directamente por el puente online usando solo el código de 8 caracteres. */
    suspend fun pairOnline(code: String) {
        val phone = Build.MODEL ?: "Android"
        val linked = withContext(Dispatchers.IO) { LinkRelay.pair(code, phone).also { it.save(vault) } }
        keep(linked)
    }

    fun forget() { pause(); vault.remove(SecretVault.LINK) }

    /** Se desconecta sin olvidar la PC. */
    fun pause() {
        job?.cancel(); hold?.cancel(); session?.close(); session = null
        _state.value = LinkState()
    }

    fun resume() { scope.launch(Dispatchers.IO) { LinkedPc.load(vault)?.let(::keep) } }

    private fun keep(first: LinkedPc) {
        job?.cancel(); session?.close()
        _state.update { if (it.holding && it.pcName == null) it.copy(pcName = first.name) else LinkState(first.name) }
        job = scope.launch {
            var pc = first
            var wait = RETRY_MS
            var refusedBefore = false
            while (true) {
                try { run(pc) { wait = RETRY_MS; refusedBefore = false } } catch (e: CancellationException) { throw e } catch (e: Exception) {
                    // Solo la primera vez: se sigue intentando, pero no hay nada nuevo que mirar.
                    if (e is LinkRejected && !refusedBefore) { refusedBefore = true; onLost() }
                    // Puede tener otra dirección: se busca por su identificador.
                    discover().firstOrNull { it.id == pc.id }?.let { f ->
                        if (f.host != pc.host || f.port != pc.port) { pc = pc.copy(host = f.host, port = f.port).also { it.save(vault) }; wait = 0 }
                    }
                } finally {
                    if (!closed() && _state.value.online) onLost()
                    val lost = !closed() && _state.value.let { it.online && it.playback.track != null }
                    _state.update { if (lost) it.copy(online = false, holding = true) else if (it.holding) it.copy(online = false) else LinkState(it.pcName) }
                    if (lost) holdOn()
                }
                if (withTimeoutOrNull(wait) { wake.receive() } != null) wait = RETRY_MS
                wait = (wait * 2).coerceIn(RETRY_MS, 60_000)
            }
        }
    }

    private suspend fun run(pc: LinkedPc, onConnected: () -> Unit) {
        val s: LinkTransport = if (pc.host.isNotBlank()) {
            val lan = LinkSession(pc)
            if (runCatching { lan.connect() }.isSuccess) {
                lan
            } else {
                lan.close()
                RelayLinkSession(pc).also { it.connect() }
            }
        } else {
            RelayLinkSession(pc).also { it.connect() }
        }
        try {
            session = s
            onConnected()
            _state.update { it.copy(online = true) }
            coroutineScope {
                val teller = launch { tell(s) }
                val inbox = Channel<Message>(Channel.UNLIMITED)
                val keeper = launch { lists.run(inbox, s::send) }
                s.listen { m -> if (m is Message.ListWant || m is Message.ListPatch || m is Message.ListDrop) inbox.send(m) else obey(s, m) }
                teller.cancel(); keeper.cancel()
            }
        } finally { session = null; s.close() }
    }

    private suspend fun obey(s: LinkTransport, m: Message) {
        when (m) {
            Message.Ping -> Unit
            is Message.State -> _state.update { it.hear(m.playback, System.currentTimeMillis()) }
            is Message.Upcoming -> _state.update { it.copy(upcoming = m.tracks) }
            is Message.Command -> act(m.action, m.value ?: 0.0)
            Message.Pull -> handOver()
            Message.Refused -> {
                // No se sabe qué tiene puesto la PC hasta que lo cuente.
                if (handed) player.play() else _state.update { it.copy(playback = Playback(), upcoming = emptyList()) }
                _refused.tryEmit(Unit)
            }
            is Message.Transfer -> {
                val asked = wanted?.takeIf { it.waiting() }
                wanted = null
                if (asked != null || !tooLate(m.playing, System.currentTimeMillis() - gaveUp)) start(s, asked?.of(m) ?: m, asked != null)
            }
            is Message.Enqueue -> scope.launch { player.enqueueHere(finder.resolve(m.tracks)) }
            is Message.WrappedSync -> onWrappedSync(m.year, m.quarter, m.entries)
            is Message.OpenWrapped -> _openWrapped.tryEmit(m.year)
            is Message.Mailbox -> onMailbox(m.key)
            else -> Unit
        }
    }

    private fun start(s: LinkTransport?, m: Message.Transfer, asked: Boolean) {
        taking?.cancel()
        taking = scope.launch { if (!take(s, m) && asked) _refused.emit(Unit) }
    }

    /** Lo último que se supo de la PC, como si lo pasara ella. */
    private fun left(pc: LinkState, playing: Boolean) =
        pc.playback.track?.let { Message.Transfer(listOf(it) + pc.upcoming, pc.playback.positionMs, playing) }

    /** Está en pausa en la PC y se pide que suene: sigue aquí, también si ella ya no está. */
    fun bring(from: Wanted, ask: List<Message> = listOf(Message.Pull)) {
        if (wanted?.waiting() == true) return
        val known = left(_state.value, true)
        wanted = from
        scope.launch {
            if (session?.let { s -> runCatching { ask.forEach { s.send(it) } }.isSuccess } == true) {
                // Puede parecer conectada y no contestar: se sigue con lo que se sabía.
                delay(PATIENCE_MS)
                if (known == null || wanted !== from) return@launch
                // Contestó sonando allí.
                if (_state.value.playback.sounds) { wanted = null; return@launch }
                gaveUp = System.currentTimeMillis()
            }
            wanted = null
            if (known != null) start(null, from.of(known), true)
        }
    }

    /** La primera suena en cuanto se encuentra; las demás se añaden detrás al ir apareciendo. */
    private suspend fun take(s: LinkTransport?, m: Message.Transfer): Boolean {
        val first = finder.resolve(m.tracks.take(1))
        if (first.isNotEmpty()) { heardHere(ended = true); player.takeOver(first, m.positionMs, m.playing) }
        val rest = finder.resolve(m.tracks.drop(1))
        when {
            first.isNotEmpty() -> player.append(rest, first[0].id)
            rest.isNotEmpty() -> player.takeOver(rest, 0, m.playing)
            else -> { runCatching { s?.send(Message.Refused) }; return false }
        }
        return true
    }

    private fun act(action: Action, value: Double) = when (action) {
        Action.PLAY -> player.play()
        Action.PAUSE -> player.pause()
        Action.NEXT -> player.next()
        Action.PREVIOUS -> player.previousTrack()
        Action.SEEK -> player.seekTo(value.toLong())
        Action.JUMP -> player.ui.value.next.getOrNull(value.toInt())?.let(player::jumpTo) ?: Unit
        Action.REMOVE -> player.ui.value.next.getOrNull(value.toInt())?.let(player::removeAt) ?: Unit
        Action.SHUFFLE -> player.setShuffle(!player.ui.value.shuffle)
        Action.REPEAT -> player.cycleRepeat()
        Action.VOLUME -> {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, (value * max).roundToInt().coerceIn(0, max), 0) }
            Unit
        }
    }

    private fun here(): Playback {
        val ui = player.ui.value
        val volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val repeat = when (ui.repeat) {
            com.nessunafiore.meisplayer.model.RepeatMode.ALL -> "all"
            com.nessunafiore.meisplayer.model.RepeatMode.ONE -> "one"
            else -> "off"
        }
        val idle = if (ui.isPlaying || ui.loading || mine == 0L) null else (System.currentTimeMillis() - mine).coerceAtLeast(0)
        return Playback(ui.current?.let(LinkTrack::of), ui.isPlaying, ui.loading, player.position.value, ui.durationMs, volume, ui.shuffle, repeat, party(), idle)
    }

    /** Cuenta lo que suena aquí, solo si cambió o pasó un rato. */
    private suspend fun tell(s: LinkTransport) {
        var told: Playback? = null
        var at = 0L
        var beat = 0L
        var queue: List<LinkTrack>? = null
        while (true) {
            val now = here()
            val elapsed = System.currentTimeMillis() - at
            if (told == null || changed(told, now, elapsed)) {
                s.send(Message.State(now)); told = now; at = System.currentTimeMillis(); beat = at
            } else if (System.currentTimeMillis() - beat >= BEAT_MS) {
                // También en pausa: así la PC sabe que este teléfono sigue conectado.
                s.send(Message.Ping); beat = System.currentTimeMillis()
            }
            val ui = player.ui.value
            val next = ui.next.take(UPCOMING).mapNotNull { ui.queue.getOrNull(it)?.let(LinkTrack::of) }
            if (next != queue) { s.send(Message.Upcoming(next)); queue = next }
            delay(400)
        }
    }

    private fun order(block: suspend (LinkTransport) -> Unit) {
        scope.launch { reach()?.let { s -> runCatching { block(s) } } }
    }

    /** La conexión, esperándola si está volviendo. */
    private suspend fun reach(): LinkTransport? {
        if (session == null && _state.value.holding) withTimeoutOrNull(HOLD_MS) { _state.first { it.online || !it.holding } }
        return session
    }

    fun command(action: Action, value: Double? = null) {
        // Pausar anula lo que se estaba esperando: no debe empezar a sonar aquí.
        if (action == Action.PAUSE) wanted = null
        // La pantalla responde al toque sin esperar la confirmación.
        _state.update { old ->
            val p = old.playback
            when (action) {
                Action.PLAY -> old.copy(playback = p.copy(playing = true), at = System.currentTimeMillis())
                Action.PAUSE -> old.copy(playback = p.copy(playing = false, loading = false, positionMs = p.positionMs + if (p.playing) System.currentTimeMillis() - old.at else 0), sounded = System.currentTimeMillis())
                Action.NEXT, Action.PREVIOUS -> old.passed(action == Action.NEXT)
                Action.SEEK -> old.copy(playback = p.copy(positionMs = value?.toLong() ?: 0), at = System.currentTimeMillis())
                Action.VOLUME -> old.copy(playback = p.copy(volume = value?.toFloat() ?: p.volume))
                else -> old
            }
        }
        order { it.send(Message.Command(action, value)) }
    }

    /** Seguir aquí lo que suena en la PC. */
    fun pull() = order { it.send(Message.Pull) }

    /** Que la PC reproduzca estas canciones. */
    fun playThere(tracks: List<Track>) {
        val songs = tracks.take(MOST).map(LinkTrack::of)
        handed = false
        // Se ve enseguida; la PC lo confirma cuando empieza.
        _state.update { it.copy(playback = it.playback.copy(track = songs.first(), playing = false, loading = true, positionMs = 0, durationMs = songs.first().durationMs), upcoming = songs.drop(1), at = System.currentTimeMillis()) }
        scope.launch {
            val s = reach()
            // La PC no volvió: suena aquí.
            if (s == null) player.playHere(tracks) else runCatching { s.send(Message.Transfer(songs, 0, true)) }
        }
    }

    fun enqueueThere(tracks: List<Track>) = order { it.send(Message.Enqueue(tracks.take(MOST).map(LinkTrack::of))) }

    /** Seguir en la PC lo que suena aquí. */
    fun push() = handOver()

    private fun handOver() {
        val ui = player.ui.value
        val current = ui.current ?: return
        // Si estaba en pausa y allí no lo encuentran, sigue en pausa.
        handed = ui.isPlaying || ui.loading
        val tracks = (listOf(current) + ui.next.take(MOST).mapNotNull { ui.queue.getOrNull(it) }).map(LinkTrack::of)
        order { it.send(Message.Transfer(tracks, player.position.value, ui.isPlaying || ui.loading)); player.pause() }
    }

    companion object {
        private const val RETRY_MS = 3_000L
        /** Lo que tarda, como mucho, en volver a conectar. */
        private const val HOLD_MS = 10_000L
        /** Lo que se espera a la PC antes de seguir sin ella. */
        private const val PATIENCE_MS = 2_500L
        private const val BEAT_MS = 5_000L
        private const val UPCOMING = 60
        /** Canciones que se pasan de una vez. */
        private const val MOST = 300

        /** Respuesta a algo que ya se dejó de esperar: no para lo que suena aquí. */
        fun tooLate(playing: Boolean, since: Long) = !playing && since in 0 until 15_000

        fun changed(old: Playback, now: Playback, elapsed: Long): Boolean {
            val expected = old.positionMs + if (old.playing) elapsed else 0
            return old.track != now.track || old.playing != now.playing || old.loading != now.loading || old.durationMs != now.durationMs || old.party != now.party ||
                old.shuffle != now.shuffle || old.repeat != now.repeat ||
                abs(old.volume - now.volume) > 0.004f || abs(expected - now.positionMs) > 1_500 || (now.playing && elapsed >= 5_000) ||
                // Pasó a llevar la música después de lo último que se contó.
                (now.idleMs != null && now.idleMs + 2_000 < elapsed)
        }
    }
}
