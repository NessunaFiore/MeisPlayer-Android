package com.nessunafiore.meisplayer.sync

import com.nessunafiore.meisplayer.link.LinkCrypto
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class SyncUi(
    val linked: Boolean = false,
    val synced: Boolean = false,
    val failed: Boolean = false,
    val offer: ResumeOffer? = null,
)

/** The queue from the current song on. [playing] false when it is paused. */
data class Playing(val tracks: List<Track>, val positionMs: Long, val playing: Boolean)

/** What the engine needs from the phone. */
interface SyncHost {
    /** The group secret and this device's slot, kept encrypted. */
    fun group(): String?
    fun saveGroup(value: String)
    fun read(key: String): String?
    fun write(key: String, value: String?)
    fun forget()
    /** Null until something has been heard since the app started. */
    suspend fun playing(): Playing?
    fun takeOver(tracks: List<Track>, positionMs: Long)
    fun log(message: String)
}

/** Keeps this phone's place in the group and offers what was played elsewhere. */
class SyncEngine(
    private val scope: CoroutineScope,
    private val host: SyncHost,
    private val store: SlotStore,
    private val deviceName: String,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val running = Mutex()
    /** Guards what [answer] and a round in flight both touch. */
    private val answers = Any()
    private val _state = MutableStateFlow(SyncUi(linked = secret() != null))
    val state: StateFlow<SyncUi> = _state.asStateFlow()

    private val copies = mutableMapOf<String, Pair<String, SharedState>>()
    /** What the server has from this device. */
    private var sent: String? = null

    private fun saved() = host.group()?.let { runCatching { JSONObject(it) }.getOrNull() }
    private fun secret(): ByteArray? = saved()?.optString("secret")?.takeIf { it.isNotEmpty() }?.let(LinkCrypto::decode)

    /** The slot this device writes; kept after leaving. */
    private fun device(): String = saved()?.optString("device")?.takeIf { it.isNotEmpty() }
        ?: LinkCrypto.random(16).joinToString("") { "%02x".format(it) }

    private fun save(secret: ByteArray?) {
        val next = JSONObject().put("device", device())
        secret?.let { next.put("secret", LinkCrypto.encode(it)) }
        host.saveGroup(next.toString())
    }

    fun link(): String? = secret()?.let(SyncKeys::toLink)

    fun create() = enter(LinkCrypto.random(32))

    /** False if the text is not a complete group link. */
    fun join(link: String): Boolean = SyncKeys.fromLink(link)?.let { enter(it) } != null

    private fun enter(secret: ByteArray) {
        if (secret() != null) return
        scope.launch {
            running.withLock {
                save(secret)
                forget()
                _state.value = SyncUi(linked = true)
            }
            sync()
        }
    }

    fun leave() {
        scope.launch {
            running.withLock {
                val secret = secret() ?: return@withLock
                // Best effort: an unused vault expires on its own.
                withContext(io) {
                    runCatching { store.delete(SyncKeys.of(secret), device()) }
                        .onFailure { host.log("could not remove this device: ${it.javaClass.simpleName}") }
                }
                save(null)
                forget()
                _state.value = SyncUi()
            }
        }
    }

    private fun forget() {
        sent = null
        copies.clear()
        host.forget()
    }

    private fun json(key: String) = host.read(key)?.let { runCatching { JSONObject(it) }.getOrNull() }

    private fun answered(): List<String> = host.read(ANSWERED)?.let { text ->
        runCatching { JSONArray(text).let { a -> List(a.length()) { a.getString(it) } } }.getOrNull()
    }.orEmpty()

    suspend fun sync() = running.withLock {
        val secret = secret() ?: return@withLock
        val now = host.playing()
        runCatching {
            withContext(io) {
                val keys = SyncKeys.of(secret)
                val device = device()
                val mine = SyncRound.resume(json(RESUME), now?.let { it.tracks to it.positionMs }, now?.playing == true, clock())
                host.write(RESUME, mine?.toString())
                var partial = false
                val remotes = SyncRound.others(store, keys, device, copies, host::log) { partial = true }
                synchronized(answers) {
                    val offer = SyncRound.offer(mine, remotes, answered(), host.read(ANSWERED_AT)?.toLongOrNull() ?: 0)
                    _state.update { it.copy(offer = offer) }
                }
                val state = SharedState(deviceName, mine).toJson()
                if (state != sent) {
                    store.put(keys, device, keys.seal(device, state))
                    sent = state
                }
                partial
            }
        }.onSuccess { partial -> _state.update { it.copy(synced = true, failed = partial) } }
            .onFailure { error ->
                // Never the message of a network error: it can carry the vault in its address.
                host.log("could not sync: ${error.javaClass.simpleName}" + ((error as? SyncRefused)?.let { " ${it.code}" } ?: ""))
                _state.update { it.copy(failed = true) }
            }
        Unit
    }

    /** Continues what the offer shows; [play] false only dismisses it. */
    fun answer(play: Boolean) {
        val offer = synchronized(answers) {
            val shown = _state.value.offer ?: return
            _state.update { it.copy(offer = null) }
            host.write(ANSWERED, JSONArray((answered() - shown.key + shown.key).takeLast(REMEMBERED)).toString())
            // [at] is the other device's clock: never past this one, or a fast one hides the rest.
            host.write(ANSWERED_AT, maxOf(minOf(shown.at, clock()), host.read(ANSWERED_AT)?.toLongOrNull() ?: 0).toString())
            shown
        }
        if (play) host.takeOver(offer.tracks, offer.positionMs)
    }

    private companion object {
        const val RESUME = "resume"
        const val ANSWERED = "answered"
        const val ANSWERED_AT = "answeredAt"
        const val REMEMBERED = 20
    }
}

/** The server answered, and said no. */
class SyncRefused(val code: Int) : java.io.IOException("sync server answered $code")
