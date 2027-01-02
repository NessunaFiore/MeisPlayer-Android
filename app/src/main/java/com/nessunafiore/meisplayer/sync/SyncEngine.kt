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
import org.json.JSONObject

data class SyncUi(
    val linked: Boolean = false,
    val synced: Boolean = false,
    val failed: Boolean = false,
    /** This phone was removed from the group, or the group changed its key without it. */
    val moved: Boolean = false,
    val offer: ResumeOffer? = null,
    val conflicts: List<ConflictUi> = emptyList(),
)

/** A clash in words: [subject] is the title of a song or the name of a setting; [list] is empty for favorites. */
data class ConflictUi(val key: String, val kind: ConflictKind, val list: String, val subject: String, val options: List<OptionUi>)
data class OptionUi(val value: Any, val device: String, val at: Long)

/** The queue from the current song on. [playing] false when it is paused. */
data class Playing(val tracks: List<Track>, val positionMs: Long, val playing: Boolean)

/** What the engine needs from the phone. */
interface SyncHost {
    /** The group secret and this device's slot, kept encrypted. */
    fun group(): String?
    fun saveGroup(value: String)
    /** What was agreed with the group, as one text. */
    fun load(): String?
    fun store(text: String?)
    /** Nothing may use the internet now. */
    fun closed(): Boolean = false
    /** The new link of the group, if one of [boxes] is for this phone. */
    fun openBox(boxes: Map<String, String>): String?
    /** Null until something has been heard since the app started. */
    suspend fun playing(): Playing?
    fun takeOver(tracks: List<Track>, positionMs: Long)
    fun log(message: String)
}

/** Keeps this phone in step with its group. */
class SyncEngine(
    private val scope: CoroutineScope,
    private val host: SyncHost,
    private val data: SyncData,
    private val mailbox: Mailbox,
    private val deviceName: String,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val running = Mutex()
    val watch = SyncWatch()
    private val _state = MutableStateFlow(SyncUi(linked = secret() != null))
    val state: StateFlow<SyncUi> = _state.asStateFlow()
    private var rest = 0L

    private fun saved() = host.group()?.let { runCatching { JSONObject(it) }.getOrNull() }
    private fun secret(): ByteArray? = saved()?.optString("secret")?.takeIf { it.isNotEmpty() }?.let(LinkCrypto::decode)
    /** The key came with the linked computer, not from a link the user pasted. */
    private fun fromPc() = saved()?.optBoolean("fromPc") == true

    /** The slot this device writes; kept after leaving. */
    private fun device(): String = saved()?.optString("device")?.takeIf { it.isNotEmpty() }
        ?: LinkCrypto.random(16).joinToString("") { "%02x".format(it) }

    private fun save(secret: ByteArray?, fromPc: Boolean = false) {
        val next = JSONObject().put("device", device()).put("fromPc", fromPc)
        secret?.let { next.put("secret", LinkCrypto.encode(it)) }
        host.saveGroup(next.toString())
    }

    private inline fun <T> local(change: (SyncLocal) -> T): T {
        val local = SyncLocal.parse(host.load())
        return change(local).also { host.store(local.toJson()) }
    }

    fun link(): String? = secret()?.let(SyncKeys::toLink)

    fun create() = enter(LinkCrypto.random(32), false)

    /** False if the text is not a complete group link. */
    fun join(link: String): Boolean = SyncKeys.fromLink(link)?.let { enter(it, false) } != null

    /** The linked computer hands over the key of its group, or the new one if it changed. */
    fun adopt(link: String) {
        val secret = SyncKeys.fromLink(link) ?: return
        val mine = secret()
        when {
            mine == null -> enter(secret, true)
            mine.contentEquals(secret) -> Unit
            fromPc() -> scope.launch {
                running.withLock { withContext(io) { move(secret) } }
                sync(true)
            }
        }
    }

    private fun enter(secret: ByteArray, fromPc: Boolean) {
        if (secret() != null) return
        scope.launch {
            running.withLock {
                save(secret, fromPc)
                host.store(null)
                _state.value = SyncUi(linked = true)
            }
            sync(true)
        }
    }

    /** Same group, another mailbox: what was agreed stays. */
    private fun move(secret: ByteArray) {
        secret()?.let { erase(SyncKeys.of(it)) }
        save(secret, fromPc())
        local { it.sent = ""; it.peers.clear() }
    }

    /** Best effort: an unused mailbox expires on its own. */
    private fun erase(keys: SyncKeys) {
        runCatching { mailbox.delete(keys, device()) }.onFailure { host.log("could not remove this device: ${it.javaClass.simpleName}") }
    }

    fun leave() { scope.launch { running.withLock { part() } } }

    /** The phone was unlinked from the computer that gave it the key. */
    fun unlinked() { if (fromPc()) leave() }

    private suspend fun part(moved: Boolean = false) {
        val secret = secret() ?: return
        withContext(io) { erase(SyncKeys.of(secret)) }
        save(null)
        host.store(null)
        _state.value = SyncUi(moved = moved)
    }

    /** What is synced here in a few bytes. Blocks. */
    fun fingerprint(): String {
        val lists = data.lists().joinToString("\n") { l -> "${l.id}:${l.name}:" + l.tracks.joinToString(",") { it.id } }
        return SyncLocal.hash(lists + data.settings().toSortedMap(), 8)
    }

    /** The app is in front again. */
    fun opened() { if (secret() != null && watch.opened(clock())) scope.launch { sync() } }

    /** The app goes away: what was waiting for its turn goes now. */
    fun closing() { if (secret() != null && watch.due != null) scope.launch { sync(true) } }

    private fun merge(local: SyncLocal) = SyncMerge(data, local, device().take(8), deviceName, clock())

    /** [asked]: by the user or by closing, which may go over the automatic allowance. */
    suspend fun sync(asked: Boolean = false) = running.withLock {
        val secret = secret() ?: return@withLock
        if (host.closed()) return@withLock
        val now = host.playing()
        runCatching { withContext(io) { round(SyncKeys.of(secret), now, asked) } }
            .onSuccess { if (it != null) part(moved = true) else _state.update { s -> s.copy(synced = true, failed = false, moved = false) } }
            .onFailure { error ->
                (error as? SyncRefused)?.restUntil(clock())?.let { rest = it }
                // Never the message of a network error: it can carry the mailbox in its address.
                host.log("could not sync: ${error.javaClass.simpleName}" + ((error as? SyncRefused)?.let { " ${it.code}" } ?: ""))
                _state.update { it.copy(failed = true) }
            }
        withContext(io) { watch.done(clock(), fingerprint()) }
    }

    /** Returns something only when the group moved without this phone. */
    private fun round(keys: SyncKeys, now: Playing?, asked: Boolean): Unit? {
        // Joining reads before writing: what the others deleted must be known first.
        val joining = !SyncLocal.parse(host.load()).joined
        val (missing, moved) = exchange(keys, now, asked, silent = joining)
        if (moved != null) return follow(moved, now, asked)
        // Just joined, or the copy expired there: leave it now.
        if (missing) exchange(keys, now, asked, silent = false).second?.let { return follow(it, now, asked) }
        show()
        return null
    }

    /** One request. Returns whether the server has nothing from here, and the notice of a new key. */
    private fun exchange(keys: SyncKeys, now: Playing?, asked: Boolean, silent: Boolean): Pair<Boolean, Map<String, String>?> {
        val local = SyncLocal.parse(host.load())
        if (clock() < rest || !SyncWatch.spend(local, clock(), asked)) throw SyncRefused(0)
        val copy = if (silent) null else merge(local).prepare(now).toJson().takeIf { SyncLocal.hash(it) != local.sent }
        host.store(local.toJson())
        val reply = mailbox.exchange(keys, device(), local.peers.mapValues { it.value.rev }, copy?.let { keys.seal(device(), it) })
        if (copy != null) local.sent = SyncLocal.hash(copy) else if (reply.mine == 0L) local.sent = ""
        val arrived = reply.slots.mapNotNull { slot ->
            val text = slot.data ?: return@mapNotNull null
            val state = keys.open(slot.device, text)?.let { runCatching { SharedState.parse(it) }.getOrNull() }
            if (state == null) host.log("unreadable device copy")
            state?.let { slot to it }
        }
        arrived.firstOrNull { it.second.moved.isNotEmpty() }?.let { return false to it.second.moved }
        merge(local).exchange(arrived.map { it.second }, now)
        for ((slot, state) in arrived) local.peers[slot.device] = Peer(slot.rev, state.name, state.resume)
        // What a device that left had brought was only in its copy: this one leaves it now.
        if (local.peers.keys.retainAll(reply.slots.map { it.device }.toSet())) local.sent = ""
        host.store(local.toJson())
        return (reply.mine == 0L && copy == null) to null
    }

    /** A device was removed and the group has a new key. Only who stays can open its box. */
    private fun follow(boxes: Map<String, String>, now: Playing?, asked: Boolean): Unit? {
        val link = host.openBox(boxes)?.let(SyncKeys::fromLink) ?: return Unit
        move(link)
        exchange(SyncKeys.of(link), now, asked, silent = false)
        show()
        return null
    }

    private fun show() {
        val local = SyncLocal.parse(host.load())
        val offer = SyncRound.offer(local.shared.resume, local.peers.values, local.answered, local.answeredAt)
        _state.update { it.copy(offer = offer, conflicts = local.conflicts.map { c -> describe(local.shared, c) }) }
    }

    private fun describe(shared: SharedState, c: Conflict): ConflictUi {
        val list = shared.lists[c.list]
        val title = list?.items?.get(c.id)?.track?.optString("title")
        return ConflictUi(c.key, c.kind, list?.name.orEmpty(), title ?: c.id, c.options.map { OptionUi(it.value, shared.devices[it.by].orEmpty(), it.at) })
    }

    /** [option] 0 is the recommended one. Travels with the next sync, like any other change. */
    fun choose(key: String, option: Int) {
        scope.launch {
            running.withLock {
                val now = host.playing()
                withContext(io) {
                    local { merge(it).choose(key, option, now) }
                    show()
                }
            }
        }
    }

    /** Continues what the offer shows; [play] false only dismisses it. */
    fun answer(play: Boolean) {
        val offer = _state.value.offer ?: return
        _state.update { it.copy(offer = null) }
        scope.launch {
            running.withLock {
                withContext(io) {
                    local {
                        it.answered = (it.answered - offer.key + offer.key).takeLast(REMEMBERED)
                        // [at] is the other device's clock: never past this one, or a fast one hides the rest.
                        it.answeredAt = maxOf(minOf(offer.at, clock()), it.answeredAt)
                    }
                }
                _state.update { if (it.offer?.key == offer.key) it.copy(offer = null) else it }
            }
        }
        if (play) host.takeOver(offer.tracks, offer.positionMs)
    }

    private companion object { const val REMEMBERED = 20 }
}
