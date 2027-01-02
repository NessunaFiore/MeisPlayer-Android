package com.nessunafiore.meisplayer.sync

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import com.nessunafiore.meisplayer.core.security.SecretVault
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.link.LinkCrypto
import com.nessunafiore.meisplayer.link.LinkedPc
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.player.toTrack
import com.nessunafiore.meisplayer.player.upcomingIndexes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.io.File
import java.io.IOException

/** The vault, the files and the player behind [SyncHost], and what makes a sync happen. */
class AndroidSyncHost(
    context: Context, private val vault: SecretVault, private val player: PlayerConnection,
    private val library: LibraryRepository, private val settings: SettingsStore, private val unlink: () -> Unit,
) : SyncHost {
    private val file = AtomicFile(File(context.filesDir, "sync.json"))
    private val signal = Channel<Unit>(Channel.CONFLATED)
    // A queue restored at startup is not something just heard.
    @Volatile private var started = false

    fun start(scope: CoroutineScope, engine: SyncEngine) {
        scope.launch {
            player.ui.first { it.isPlaying }
            started = true
        }
        scope.launch { library.version.collect { signal.trySend(Unit) } }
        scope.launch { settings.state.collect { signal.trySend(Unit) } }
        scope.launch {
            player.ui.map { it.isPlaying }.distinctUntilChanged().collect { playing ->
                signal.trySend(Unit)
                // Android may end the app before the server is reached.
                if (!playing && started) engine.remember()
            }
        }
        scope.launch {
            delay(OPENING)
            engine.begin()
            while (true) {
                // Waits for something to happen here: without changes there is nothing to ask the server.
                val due = engine.watch.due
                if (due == null) signal.receive()
                else withTimeoutOrNull((due - System.currentTimeMillis()).coerceAtLeast(0)) { signal.receive() }
                if (!engine.state.value.linked) { delay(OPENING); continue }
                val print = withContext(Dispatchers.IO) { engine.fingerprint() }
                if (engine.watch.look(System.currentTimeMillis(), print, player.ui.value.isPlaying)) engine.sync()
            }
        }
    }

    override fun group() = vault.get(SecretVault.SYNC)
    override fun saveGroup(value: String) = vault.put(SecretVault.SYNC, value)

    @Synchronized
    override fun load(): String? = runCatching { file.readFully().toString(Charsets.UTF_8) }.getOrNull()

    @Synchronized
    override fun store(text: String?) {
        if (text == null) return file.delete()
        val out = file.startWrite()
        try {
            out.write(text.toByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            throw e
        }
    }

    override fun closed() = settings.value.offline

    override fun openBox(boxes: Map<String, String>): String? {
        val pc = LinkedPc.load(vault) ?: return null
        val box = boxes[pc.device] ?: return null
        return runCatching { JSONArray("[${LinkCrypto.open(pc.key, "mailbox", box)}]").getString(0) }.getOrNull()
    }

    override fun removed(boxes: Map<String, String>) {
        val pc = LinkedPc.load(vault) ?: return
        // Only if that same computer says so, and it left nothing for this phone.
        if (boxes[""] == pc.id && pc.device !in boxes) unlink()
    }

    override suspend fun playing(): Playing? {
        if (!started) return null
        return runCatching {
            player.edit { p ->
                val current = p.currentMediaItem?.toTrack() ?: return@edit null
                val after = upcomingIndexes(p).mapNotNull { p.getMediaItemAt(it).toTrack() }
                Playing((listOf(current) + after).take(SyncRound.AHEAD), p.currentPosition.coerceAtLeast(0), p.isPlaying)
            }
        }.getOrNull()
    }

    override fun takeOver(tracks: List<Track>, positionMs: Long) = player.takeOver(tracks, positionMs, true)

    override fun log(message: String) {
        Log.w("MeisSync", message)
    }

    private companion object { const val OPENING = 2_000L }
}
