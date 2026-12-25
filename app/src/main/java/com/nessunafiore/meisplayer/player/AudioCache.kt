package com.nessunafiore.meisplayer.player

import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/** Caché de audio en streaming con límite máximo de 2 GB (regla del escritorio). */
class AudioCache(context: Context) {
    val cache: SimpleCache = SimpleCache(
        File(context.cacheDir, "audio"), LeastRecentlyUsedCacheEvictor(MAX_BYTES), StandaloneDatabaseProvider(context),
    )

    val usedBytes: Long get() = cache.cacheSpace

    fun clear() {
        for (key in cache.keys.toList()) runCatching { cache.removeResource(key) }
    }

    companion object { const val MAX_BYTES = 2L * 1024 * 1024 * 1024 }
}
