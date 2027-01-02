package com.nessunafiore.meisplayer.sync

import com.nessunafiore.meisplayer.link.LinkCrypto
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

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
    private var tooBig = false
    private val _state = MutableStateFlow(SyncUi(linked = secret() != null))
    val state: StateFlow<SyncUi> = _state.asStateFlow()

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

    fun create() = enter(LinkCrypto.random(32), false) { it.startOver() }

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

    private fun enter(secret: ByteArray, fromPc: Boolean, prepare: (SyncLocal) -> Unit = SyncLocal::setAside) {
        if (secret() != null) return
        scope.launch {
            running.withLock {
                save(secret, fromPc)
                withContext(io) { local { prepare(it); it.moved = false } }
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
        withContext(io) {
            erase(SyncKeys.of(secret))
            save(null)
            local { it.setAside(); it.moved = moved }
        }
        watch.done(clock(), "")
        _state.value = SyncUi(moved = moved)
    }

    /** What is synced here in a few bytes. Blocks. */
    fun fingerprint(): String {
        return SyncLocal.hash(data.outline() + data.settings().toSortedMap(), 8)
    }

    @Volatile private var shown = false

    /** The user opens the app, which may have been playing without its window. */
    fun launched() {
        shown = true
        if (secret() != null && watch.synced && watch.started(clock())) scope.launch { sync(true) }
    }

    /** The user read that this phone is out. */
    fun understood() {
        _state.update { it.copy(moved = false) }
        scope.launch { running.withLock { withContext(io) { local { it.moved = false } } } }
    }

    /** Notes where the music was left. Without asking the server: the next sync takes it. */
    fun remember() {
        if (secret() == null) return
        scope.launch { note() }
    }

    private suspend fun note() = running.withLock {
        val now = host.playing() ?: return@withLock
        withContext(io) { local { if (it.active) merge(it).place(now) } }
    }

    /** The user ends the app. Returns when what is here was sent; [heard]: the music stopped just now. */
    suspend fun ending(heard: Boolean) {
        if (secret() == null) return
        // Otherwise, what was waiting already left when the app went out of sight.
        if (!heard) return running.withLock { }
        note()
        sync(asked = true)
    }

    /** The computer went away: it may have left its last changes, or have removed this phone. */
    fun parted() {
        if (secret() == null) return
        scope.launch {
            delay(SETTLING)
            if (watch.started(clock())) sync()
        }
    }

    /** The process starts, perhaps without the user. Syncs if they opened it, if it is time or if something was left to send. */
    suspend fun begin() {
        if (secret() == null) {
            val moved = withContext(io) { SyncLocal.parse(host.load()).moved }
            return _state.update { it.copy(moved = moved) }
        }
        val last = withContext(io) { SyncLocal.parse(host.load()).also { watch.restore(minOf(it.last, clock()), it.lists) }.last }
        if (last == 0L || watch.opened(clock()) || (shown && watch.started(clock()))) sync(shown)
    }

    /** The user cleared the history of this phone. */
    fun historyCleared() {
        scope.launch {
            running.withLock { withContext(io) { if (host.load() != null) local { if (it.active) it.forgetHistory(clock()) } } }
            if (secret() != null) watch.missed(clock())
        }
    }

    /** The app is in front again. */
    fun opened() { if (secret() != null && watch.opened(clock())) scope.launch { sync() } }

    /** The app goes away: what was waiting for its turn goes now. */
    fun closing() { if (secret() != null && watch.due != null) scope.launch { sync(true) } }

    private fun merge(local: SyncLocal) = SyncMerge(data, local, device().take(8), deviceName, clock())

    /** [asked]: by the user or by closing, which may go over the automatic allowance. */
    suspend fun sync(asked: Boolean = false) = running.withLock {
        val secret = secret() ?: return@withLock
        if (host.closed()) return@withLock watch.done(clock(), withContext(io) { fingerprint() })
        val now = host.playing()
        runCatching { withContext(io) { round(SyncKeys.of(secret), now, asked) } }
            .onSuccess { boxes ->
                if (boxes == null) _state.update { it.copy(synced = true, failed = tooBig, spent = false, moved = false) }
                else { part(moved = true); host.removed(boxes) }
            }
            .onFailure { error ->
                // Never the message of a network error: it can carry the mailbox in its address.
                host.log("could not sync: ${error.javaClass.simpleName}" + ((error as? SyncRefused)?.let { " ${it.code}" } ?: ""))
                val used = withContext(io) {
                    watch.failed(clock(), fingerprint())
                    SyncLocal.parse(host.load()).let { it.day == clock() / SyncWatch.DAY && it.spent >= SyncWatch.DAILY }
                }
                _state.update { it.copy(failed = !used, spent = used) }
            }
    }

    /** Returns something only when the group moved without this phone. */
    private fun round(keys: SyncKeys, now: Playing?, asked: Boolean): Map<String, String>? {
        // Joining reads before writing: what the others deleted must be known first.
        val joining = !SyncLocal.parse(host.load()).active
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
        if (!SyncWatch.spend(local, clock(), asked)) throw SyncRefused(0)
        val before = fingerprint()
        val copy = if (silent) null else data.atomically { merge(local).prepare(now) }.toJson().takeIf { SyncLocal.hash(it) != local.sent }
        host.store(local.toJson())
        val sealed = copy?.let { fitting(keys, it) }
        tooBig = copy != null && sealed == null
        val reply = try {
            mailbox.exchange(keys, device(), local.peers.mapValues { it.value.rev }, sealed)
        } catch (e: SyncRefused) {
            // Kept: opening the app again must not insist either.
            e.restUntil(clock())?.let { local.rest = it; host.store(local.toJson()) }
            throw e
        }
        if (sealed != null) local.sent = SyncLocal.hash(copy) else if (reply.mine == 0L) local.sent = ""
        val arrived = reply.slots.mapNotNull { slot ->
            val text = slot.data ?: return@mapNotNull null
            val state = keys.open(slot.device, text)?.let { runCatching { SharedState.parse(it) }.getOrNull() }
            if (state == null) host.log("unreadable device copy")
            state?.let { slot to it }
        }
        arrived.firstOrNull { it.second.moved.isNotEmpty() }?.let { return false to it.second.moved }
        val (missed, changed) = data.atomically {
            val meanwhile = fingerprint() != before
            val changed = merge(local).exchange(arrived.map { it.second }, now)
            local.lists = fingerprint()
            meanwhile to changed
        }
        if (changed) data.written()
        local.last = clock()
        watch.merged(local.last, local.lists)
        watch.spent = local.spent
        if (missed) watch.missed(local.last)
        for ((slot, state) in arrived) local.peers[slot.device] = Peer(slot.rev, state.name, state.resume)
        // What a device that left had brought was only in its copy: this one leaves it now.
        if (local.peers.keys.retainAll(reply.slots.map { it.device }.toSet())) local.sent = ""
        host.store(local.toJson())
        return (reply.mine == 0L && copy == null) to null
    }

    /** The server takes up to [LARGEST]: the history stays behind first. Null if not even the lists fit: then it only receives. */
    private fun fitting(keys: SyncKeys, copy: String): String? {
        val whole = keys.seal(device(), copy)
        if (whole.length <= LARGEST) return whole
        val lists = SharedState.parse(copy).apply { plays.clear(); skips.clear() }
        return keys.seal(device(), lists.toJson()).takeIf { it.length <= LARGEST }
    }

    /** A device was removed and the group has a new key. Only who stays can open its box. */
    private fun follow(boxes: Map<String, String>, now: Playing?, asked: Boolean): Map<String, String>? {
        val link = host.openBox(boxes)?.let(SyncKeys::fromLink) ?: return boxes
        move(link)
        exchange(SyncKeys.of(link), now, asked, silent = false)
        show()
        return null
    }

    private fun show() {
        val local = SyncLocal.parse(host.load())
        val offer = SyncRound.offer(local.shared.resume, local.peers.values, local.answered, local.answeredAt)
        _state.update { it.copy(offer = offer, conflicts = local.conflicts.map { c -> ConflictUi.of(local.shared, c) }) }
    }

    /** [option] 0 is the recommended one. Travels with the next sync, like any other change. */
    fun choose(key: String, option: Int) {
        scope.launch {
            running.withLock {
                val now = host.playing()
                withContext(io) {
                    val changed = local { l -> data.atomically { merge(l).choose(key, option, now) } }
                    if (changed) data.written()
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

    private companion object {
        const val REMEMBERED = 20
        const val SETTLING = 5_000L
        const val LARGEST = 1_000_000
    }
}
