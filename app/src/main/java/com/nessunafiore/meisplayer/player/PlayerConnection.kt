package com.nessunafiore.meisplayer.player

import android.content.ComponentName
import android.content.Context
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.nessunafiore.meisplayer.model.RepeatMode
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlayerUi(
    val current: Track? = null,
    val queue: List<Track> = emptyList(),
    val index: Int = -1,
    val isPlaying: Boolean = false,
    val loading: Boolean = false,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
)

/**
 * Lado interfaz del reproductor: un MediaController hacia PlaybackService. El servicio (ExoPlayer) es la
 * única autoridad de cola y estado; aquí solo se refleja y se envían órdenes.
 */
class PlayerConnection(private val context: Context, private val scope: CoroutineScope) {
    private var controller: MediaController? = null
    private val pending = ArrayDeque<(MediaController) -> Unit>()

    private val _ui = MutableStateFlow(PlayerUi())
    val ui: StateFlow<PlayerUi> = _ui.asStateFlow()
    private val _errors = kotlinx.coroutines.flow.MutableSharedFlow<Long>(extraBufferCapacity = 2)
    /** Se emite cuando el reproductor falla; la interfaz muestra un aviso. */
    val errors: kotlinx.coroutines.flow.SharedFlow<Long> = _errors
    private val _position = MutableStateFlow(0L)
    val position: StateFlow<Long> = _position.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = publish(player)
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
            loading = p.playbackState == Player.STATE_BUFFERING, durationMs = p.duration.takeIf { it > 0 } ?: cur?.durationMs ?: 0,
            shuffle = p.shuffleModeEnabled,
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

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) = run { c ->
        if (tracks.isEmpty()) return@run
        val start = if (shuffle) tracks.indices.random() else startIndex.coerceIn(tracks.indices)
        c.shuffleModeEnabled = shuffle
        c.setMediaItems(tracks.map { it.toMediaItem() }, start, 0)
        c.prepare(); c.play()
    }

    /** Radio: si [track] ya suena se conserva tal cual y se reemplaza el resto de la cola. */
    fun playRadio(track: Track, similar: List<Track>) = run { c ->
        if (c.currentMediaItem?.mediaId != track.id) { playTracks(listOf(track) + similar); return@run }
        val at = c.currentMediaItemIndex
        c.shuffleModeEnabled = false
        if (at + 1 < c.mediaItemCount) c.removeMediaItems(at + 1, c.mediaItemCount)
        if (at > 0) c.removeMediaItems(0, at)
        c.addMediaItems(similar.map(Track::toMediaItem))
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
        c.play()
    }

    fun playNow(track: Track) = playTracks(listOf(track))
    fun enqueue(tracks: List<Track>) = run { c -> c.addMediaItems(tracks.map(Track::toMediaItem)); if (c.playbackState == Player.STATE_IDLE) { c.prepare() } }
    fun playNext(tracks: List<Track>) = run { c -> c.addMediaItems((c.currentMediaItemIndex + 1).coerceAtLeast(0), tracks.map(Track::toMediaItem)) }
    fun removeAt(index: Int) = run { it.removeMediaItem(index) }
    fun move(from: Int, to: Int) = run { it.moveMediaItem(from, to) }
    fun jumpTo(index: Int) = run { it.seekTo(index, 0); it.play() }
    fun clearQueue() = run { it.stop(); it.clearMediaItems() }

    fun toggle() = run { if (it.isPlaying) it.pause() else { if (it.playbackState == Player.STATE_IDLE) it.prepare(); it.play() } }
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
