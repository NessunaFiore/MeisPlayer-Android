package com.nessunafiore.meisplayer.player

import android.content.ComponentName
import android.content.Context
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.nessunafiore.meisplayer.model.RepeatMode
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.skin.LocalMusic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlayerUi(
    val current: Track? = null,
    val queue: List<Track> = emptyList(),
    val index: Int = -1,
    /** Posiciones de las que vienen, en el orden en que sonarán (también en aleatorio). */
    val next: List<Int> = emptyList(),
    /** Posiciones de las que van antes de la actual, en su orden. */
    val played: List<Int> = emptyList(),
    val isPlaying: Boolean = false,
    val loading: Boolean = false,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
)

/** Otro dispositivo donde está sonando la música: lo que se elige aquí va allí. Falso si toca hacerlo aquí. */
interface Elsewhere {
    fun play(tracks: List<Track>): Boolean
    fun enqueue(tracks: List<Track>): Boolean
}

/** Posiciones que sonarán después de la actual, en su orden. */
fun upcomingIndexes(p: Player): List<Int> = walk(p) { getNextWindowIndex(it, Player.REPEAT_MODE_OFF, p.shuffleModeEnabled) }

/** Posiciones que van antes de la actual, en su orden. */
fun playedIndexes(p: Player): List<Int> = walk(p) { getPreviousWindowIndex(it, Player.REPEAT_MODE_OFF, p.shuffleModeEnabled) }.reversed()

/** Por cuál se empieza; null si no hay ninguna. */
fun startOf(count: Int, asked: Int, shuffle: Boolean): Int? = if (count <= 0) null else if (shuffle) (0 until count).random() else asked.coerceIn(0, count - 1)

private fun walk(p: Player, step: Timeline.(Int) -> Int): List<Int> {
    val line = p.currentTimeline
    if (line.isEmpty) return emptyList()
    return generateSequence(p.currentMediaItemIndex) { i -> line.step(i).takeIf { it != C.INDEX_UNSET } }.drop(1).take(line.windowCount).toList()
}

/**
 * Lado interfaz del reproductor: un MediaController hacia PlaybackService. El servicio (ExoPlayer) es la
 * única autoridad de cola y estado; aquí solo se refleja y se envían órdenes.
 */
class PlayerConnection(private val context: Context, private val scope: CoroutineScope, private val suggestions: Suggestions) {
    private var controller: MediaController? = null
    var elsewhere: Elsewhere? = null
    private val pending = ArrayDeque<(MediaController) -> Unit>()

    private val _ui = MutableStateFlow(PlayerUi())
    val ui: StateFlow<PlayerUi> = _ui.asStateFlow()
    val suggested: StateFlow<Suggested> = suggestions.state
    private val _errors = kotlinx.coroutines.flow.MutableSharedFlow<Long>(extraBufferCapacity = 2)
    /** Se emite cuando el reproductor falla; la interfaz muestra un aviso. */
    val errors: kotlinx.coroutines.flow.SharedFlow<Long> = _errors
    private val _position = MutableStateFlow(0L)
    val position: StateFlow<Long> = _position.asStateFlow()

    /** Android la calló (una llamada, auriculares desconectados); no es una pausa del usuario. */
    var silenced = false
        private set
    private var seeks = 0

    /** Hilo principal: dentro de [edit]. */
    fun seen(p: Player) = RoomPlayer.seen(p, silenced, seeks)

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = publish(player)
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            silenced = !playWhenReady && (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS || reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)
        }
        override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK && old.mediaItemIndex == new.mediaItemIndex) seeks++
        }
        // Un fallo de reproducción no salta de pista: se muestra el aviso (lo publica StreamResolver) y se detiene.
        override fun onPlayerError(error: PlaybackException) {
            _errors.tryEmit(System.currentTimeMillis())
        }
    }

    init {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            val c = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = c
            c.addListener(listener)
            publish(c)
            while (pending.isNotEmpty()) pending.removeFirst()(c)
        }, ContextCompat.getMainExecutor(context))
        // MediaController solo puede leerse desde su hilo (principal); desde otro, la posición no avanzaba.
        scope.launch(Dispatchers.Main) {
            while (true) {
                controller?.let { if (it.isPlaying) _position.value = it.currentPosition }
                delay(100)
            }
        }
    }

    private fun publish(p: Player) {
        val items = (0 until p.mediaItemCount).mapNotNull { p.getMediaItemAt(it).toTrack() }
        val cur = p.currentMediaItem?.toTrack()
        _position.value = p.currentPosition.coerceAtLeast(0)
        _ui.value = PlayerUi(
            current = cur, queue = items, index = p.currentMediaItemIndex, isPlaying = p.isPlaying,
            loading = p.playbackState == Player.STATE_BUFFERING && p.playWhenReady, durationMs = p.duration.takeIf { it > 0 } ?: cur?.durationMs ?: 0,
            shuffle = p.shuffleModeEnabled, next = upcomingIndexes(p), played = playedIndexes(p),
            repeat = when (p.repeatMode) { Player.REPEAT_MODE_ALL -> RepeatMode.ALL; Player.REPEAT_MODE_ONE -> RepeatMode.ONE; else -> RepeatMode.OFF },
        )
    }

    /** Media3 exige el hilo principal: las órdenes que llegan de otro (radio, importaciones) se pasan a él. */
    private fun run(block: (MediaController) -> Unit) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            ContextCompat.getMainExecutor(context).execute { run(block) }
            return
        }
        val c = controller
        if (c != null) block(c) else pending.addLast(block)
    }

    /** Cambia la cola con el estado a la vista y devuelve el resultado; falla si el reproductor aún no está listo. */
    suspend fun <T> edit(block: (Player) -> T): T = withContext(Dispatchers.Main) { block(checkNotNull(controller)) }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val there = elsewhere?.play(if (shuffle) tracks.shuffled() else tracks.drop(startIndex.coerceIn(tracks.indices))) == true
        if (!there) playHere(tracks, startIndex, shuffle)
    }

    /** En este teléfono, aunque la música esté en otro dispositivo. */
    fun playHere(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) = run { c ->
        val start = startOf(tracks.size, startIndex, shuffle) ?: return@run
        suggestions.clear()
        c.shuffleModeEnabled = shuffle
        c.setMediaItems(tracks.map { it.toMediaItem() }, start, 0)
        c.prepare(); c.play()
    }

    /** Radio: si [track] ya suena se conserva tal cual y se reemplaza el resto de la cola. */
    fun playRadio(track: Track, similar: List<Track>) { if (elsewhere?.play(listOf(track) + similar) != true) radioHere(track, similar) }

    private fun radioHere(track: Track, similar: List<Track>) = run { c ->
        if (c.currentMediaItem?.mediaId != track.id) { playHere(listOf(track) + similar); return@run }
        suggestions.clear()
        val at = c.currentMediaItemIndex
        c.shuffleModeEnabled = false
        if (at + 1 < c.mediaItemCount) c.removeMediaItems(at + 1, c.mediaItemCount)
        if (at > 0) c.removeMediaItems(0, at)
        c.addMediaItems(similar.map { it.toMediaItem() })
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
        c.play()
    }

    fun playNow(track: Track) = playTracks(listOf(track))
    /** Suenan a continuación, detrás de las que se añadieron antes y aún esperan. */
    fun enqueue(tracks: List<Track>) { if (elsewhere?.enqueue(tracks) != true) enqueueHere(tracks) }

    fun enqueueHere(tracks: List<Track>) = run { c ->
        if (tracks.isEmpty()) return@run
        val waiting = upcomingIndexes(c)
        val after = asked?.let { id -> waiting.firstOrNull { c.getMediaItemAt(it).mediaId == id } }
        val at = if (c.mediaItemCount == 0) 0 else (after ?: c.currentMediaItemIndex) + 1
        c.addMediaItems(at, tracks.map { it.toMediaItem() })
        asked = tracks.last().id
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
    }
    /** Suena justo después de la actual, por delante de las que se añadieron antes. En otro dispositivo, se añade a su cola. */
    fun playNext(track: Track) { if (elsewhere?.enqueue(listOf(track)) != true) nextHere(track) }

    private fun nextHere(track: Track) = run { c ->
        // Lo que se añada después va detrás de lo que ya esperaba; si no había nada, detrás de esta.
        val waiting = upcomingIndexes(c).any { c.getMediaItemAt(it).mediaId == asked }
        c.addMediaItem(if (c.mediaItemCount == 0) 0 else c.currentMediaItemIndex + 1, track.toMediaItem())
        if (!waiting) asked = track.id
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
    }
    /** La última que se añadió a la cola. */
    private var asked: String? = null
    fun removeAt(index: Int) = run { it.removeMediaItem(index) }
    fun move(from: Int, to: Int) = run { it.moveMediaItem(from, to) }
    fun jumpTo(index: Int) = run { it.seekTo(index, 0); it.play() }
    fun clearQueue() = run { suggestions.clear(); it.stop(); it.clearMediaItems() }
    /** Lo que sigue en [p], sin las propuestas que esperan detrás. */
    fun upcoming(p: Player): List<Int> {
        val next = upcomingIndexes(p)
        return next - suggestions.value.places(next) { p.getMediaItemAt(it).mediaId }.values.toSet()
    }
    /** Suena una de las propuestas; las demás quedan en la cola con ella. */
    fun playSuggested(id: String) = run { c ->
        val now = suggestions.value
        val place = if (now.waiting) now.places(upcomingIndexes(c)) { c.getMediaItemAt(it).mediaId }[id]
        else now.tracks.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.plus(c.mediaItemCount)
        if (place == null) return@run
        if (!now.waiting) { suggestions.clear(); c.addMediaItems(now.tracks.map { it.toMediaItem() }) }
        c.seekTo(place, 0)
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
        c.play()
    }
    /** Quita una canción de las recomendaciones pendientes (y del reproductor si ya esperaba detrás). */
    fun removeSuggested(id: String) = run { c ->
        val now = suggestions.value
        if (now.waiting) {
            now.places(upcomingIndexes(c)) { c.getMediaItemAt(it).mediaId }[id]?.let { c.removeMediaItem(it) }
        }
        suggestions.remove(id)
    }

    fun toggle() = run { if (it.isPlaying) it.pause() else { if (it.playbackState == Player.STATE_IDLE) it.prepare(); it.play() } }
    fun play() = run { if (it.playbackState == Player.STATE_IDLE) it.prepare(); it.play() }
    fun pause() = run { it.pause() }
    /** Sigue aquí lo que sonaba en otro dispositivo, en el mismo punto. */
    fun takeOver(tracks: List<Track>, positionMs: Long, playing: Boolean) = run { c ->
        suggestions.clear()
        c.shuffleModeEnabled = false
        c.setMediaItems(tracks.map { it.toMediaItem() }, 0, positionMs.coerceAtLeast(0))
        c.prepare(); if (playing) c.play() else c.pause()
    }
    /** Deja en la cola solo [kept], por su id. Si la actual no está, queda en pausa en la siguiente. */
    fun keepOnly(kept: Map<String, Track>) = run { c ->
        val ids = (0 until c.mediaItemCount).map { c.getMediaItemAt(it).mediaId }
        val items = ids.mapNotNull { kept[it]?.toMediaItem() }
        suggestions.clear()
        if (items.isEmpty()) { c.stop(); c.clearMediaItems(); return@run }
        val (at, same) = LocalMusic.place(ids, c.currentMediaItemIndex, kept.keys)
        val position = if (same) c.currentPosition else 0
        if (!same) c.pause()
        c.setMediaItems(items, at.coerceAtMost(items.lastIndex), position)
        c.prepare()
    }
    /** Al final de la cola, si sigue siendo la que empezó con [first]. */
    fun append(tracks: List<Track>, first: String) = run { c ->
        if (tracks.isNotEmpty() && (0 until c.mediaItemCount).any { c.getMediaItemAt(it).mediaId == first }) c.addMediaItems(tracks.map { it.toMediaItem() })
    }
    fun next() = run { it.seekToNextMediaItem() }
    fun previous() = run { it.seekToPrevious() }
    /** Va a la canción anterior sin importar cuánto lleve la actual; en la primera, la reinicia. */
    fun previousTrack() = run { if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem() else it.seekTo(0) }
    fun seekTo(ms: Long) = run { it.seekTo(ms); _position.value = ms }
    fun setShuffle(on: Boolean) = run { it.shuffleModeEnabled = on }
    fun cycleRepeat() = run {
        it.repeatMode = when (it.repeatMode) { Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL; Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE; else -> Player.REPEAT_MODE_OFF }
    }
}
