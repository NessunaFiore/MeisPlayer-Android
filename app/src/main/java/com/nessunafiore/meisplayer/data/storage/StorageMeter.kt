package com.nessunafiore.meisplayer.data.storage

import android.content.Context
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.nessunafiore.meisplayer.download.MediaStoreSaver
import com.nessunafiore.meisplayer.player.AudioCache

/** Bytes que ocupa la app: lo que se puede limpiar ([songs] y [covers]) y las descargas, que no se tocan. */
data class StorageUse(val downloads: Long = 0, val songs: Long = 0, val covers: Long = 0) {
    val cache get() = songs + covers
    val total get() = downloads + cache
}

/** Mide y limpia la caché. Llamar fuera del hilo principal. */
@OptIn(ExperimentalCoilApi::class)
class StorageMeter(private val context: Context, private val audio: AudioCache) {
    fun measure() = StorageUse(MediaStoreSaver.usedBytes(context), audio.usedBytes, context.imageLoader.diskCache?.size ?: 0)

    /** Solo la caché: las descargas, las listas y las preferencias se quedan. */
    fun clearCache() {
        audio.clear()
        context.imageLoader.diskCache?.clear()
        context.imageLoader.memoryCache?.clear()
    }
}
