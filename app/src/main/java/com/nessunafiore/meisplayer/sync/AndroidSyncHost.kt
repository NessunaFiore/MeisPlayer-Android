package com.nessunafiore.meisplayer.sync

import android.content.Context
import android.util.Log
import com.nessunafiore.meisplayer.core.security.SecretVault
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.player.toTrack
import com.nessunafiore.meisplayer.player.upcomingIndexes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The vault, the preferences and the player behind [SyncHost], and when to run a round. */
class AndroidSyncHost(context: Context, private val vault: SecretVault, private val player: PlayerConnection) : SyncHost {
    private val prefs = context.getSharedPreferences("sync", Context.MODE_PRIVATE)
    // A queue restored at startup is not something just heard.
    @Volatile private var started = false

    fun start(scope: CoroutineScope, engine: SyncEngine) {
        scope.launch {
            player.ui.first { it.isPlaying }
            started = true
        }
        scope.launch {
            delay(5_000)
            while (true) {
                engine.sync()
                delay(60_000)
            }
        }
        // Pausing or changing song is when another device is about to be picked up: do not wait.
        scope.launch {
            player.ui.map { it.current?.id to it.isPlaying }.distinctUntilChanged().drop(1).conflate().collect {
                delay(1_500)
                engine.sync()
            }
        }
    }

    override fun group() = vault.get(SecretVault.SYNC)
    override fun saveGroup(value: String) = vault.put(SecretVault.SYNC, value)
    override fun read(key: String): String? = prefs.getString(key, null)
    override fun write(key: String, value: String?) = prefs.edit().putString(key, value).apply()
    override fun forget() = prefs.edit().clear().apply()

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
}
