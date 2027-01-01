package com.nessunafiore.meisplayer.online

import com.nessunafiore.meisplayer.link.LinkTrackFinder
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.streaming.Radio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

data class OnlineState(
    /** Código para invitar; null si no estás en ninguna. */
    val code: String? = null, val me: String? = null, val host: Boolean = false, val connected: Boolean = false, val room: RoomState? = null,
    /** Reloj de aquí menos el del servidor. */
    val offset: Long = 0,
) {
    fun position(now: Long = System.currentTimeMillis()): Long = room?.run { positionMs + if (playing) (now - offset - at).coerceAtLeast(0) else 0 } ?: 0
    /** ¿Tiene que sonar en este dispositivo? */
    val here get() = room?.let { it.everywhere || it.player == me } ?: false
}

enum class OnlineNotice { ADDED, DUP, QUEUE_FULL, FAST, REFUSED, OVER, FULL, LOST }

/**
 * Party online: varias apps, cada una en su casa, comparten una cola. El servidor solo reparte avisos (qué se agregó,
 * quitó, movió o pausó); cada app busca y reproduce la canción por su cuenta y calcula sola por qué minuto va.
 */
class OnlineParty(
    private val scope: CoroutineScope, http: OkHttpClient, private val player: PlayerConnection,
    private val finder: LinkTrackFinder, private val radio: Radio,
) {
    private val http by lazy { RoomSocket.client(http) }
    private val _state = MutableStateFlow(OnlineState())
    val state: StateFlow<OnlineState> = _state.asStateFlow()
    private val _notices = MutableSharedFlow<OnlineNotice>(extraBufferCapacity = 4)
    val notices: SharedFlow<OnlineNotice> = _notices
    private val turn = Mutex()
    private val asks = Channel<Ask>(32)
    private var job: Job? = null

    val active get() = _state.value.code != null

    /** Crea una sala con lo que está sonando aquí. */
    suspend fun create(name: String, photo: String?) = turn.withLock {
        if (active) return@withLock
        val (code, key) = RoomSocket.create(http)
        enter(code, name, photo, key)
    }

    /** Falla con [RoomOver] si el código no existe. */
    suspend fun join(text: String, name: String, photo: String?) = turn.withLock {
        if (active) return@withLock
        enter(cleanCode(text) ?: throw RoomOver(), name, photo, null)
    }

    private suspend fun enter(code: String, name: String, photo: String?, hostKey: String?) {
        // Secreto de esta app: permite volver a la sala como la misma persona.
        val me = SecureRandom().let { r -> String(CharArray(24) { SECRET[r.nextInt(SECRET.length)] }) }
        val seeds = player.ui.value.queue
            .mapNotNull { it.videoId }
            .filter { YT_ID.matches(it) }
            .distinct()
            .take(3)
        val join = JSONObject()
            .put("t", "join")
            .put("me", me)
            .put("name", name)
            .put("photo", photo ?: JSONObject.NULL)
            .put("seeds", JSONArray(seeds))
            .put("hostKey", hostKey ?: JSONObject.NULL)
        // La primera conexión se espera: así un código malo da error aquí mismo.
        val first = RoomSocket.open(http, code, join)
        while (asks.tryReceive().isSuccess) Unit
        _state.value = OnlineState(code, host = hostKey != null, connected = true)
        job = scope.launch { run(code, join, first) }
    }

    fun ask(ask: Ask) { asks.trySend(ask) }

    /** Sale de la sala. La música sigue sonando aquí. */
    fun leave() { job?.cancel(); _state.value = OnlineState() }

    private suspend fun run(code: String, join: JSONObject, first: RoomSocket) {
        val session = RoomSession(player, finder, radio, asks, _state) { _notices.tryEmit(it) }
        var socket: RoomSocket? = first
        try {
            if (_state.value.host) session.bringQueue()
            var tries = 0
            while (tries <= RETRIES) {
                try {
                    val open = socket ?: RoomSocket.open(http, code, join)
                    socket = open
                    session.talk(open) { tries = 0 }
                } catch (e: CancellationException) { throw e } catch (e: RoomOver) {
                    return finish(if (e.full) OnlineNotice.FULL else OnlineNotice.OVER)
                } catch (_: Exception) {}
                socket?.close(); socket = null
                tries++
                _state.update { it.copy(connected = false) }
                delay(tries.coerceAtMost(15) * 1_000L)
            }
            finish(OnlineNotice.LOST)
        } finally { socket?.close() }
    }

    private fun finish(why: OnlineNotice) { _state.value = OnlineState(); _notices.tryEmit(why) }

    companion object {
        private const val RETRIES = 40
        private const val SECRET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val QR = "MEISPARTY:"
        private val YT_ID = Regex("[A-Za-z0-9_-]{11}")

        fun qr(code: String) = QR + code

        /** Admite minúsculas, espacios y guiones, y el texto del QR. */
        fun cleanCode(text: String): String? =
            text.trim().uppercase().removePrefix(QR).filterNot { it.isWhitespace() || it == '-' }.takeIf { Regex("[A-Z0-9]{8}").matches(it) }
    }
}
