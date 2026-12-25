package com.nessunafiore.meisplayer.streaming.method

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.ResolvedStream
import com.nessunafiore.meisplayer.streaming.StreamException

/** Una forma de conseguir el audio de una canción. StreamResolver las prueba en orden hasta que una responde. */
abstract class StreamMethod(val name: String) {
    @Volatile private var pausedUntil = 0L
    val available: Boolean get() = System.currentTimeMillis() > pausedUntil

    open fun handles(videoId: String): Boolean = !videoId.startsWith(Track.AUDIUS_PREFIX)

    abstract suspend fun resolve(videoId: String): ResolvedStream

    /** Qué motivo de fallo se le cuenta al usuario; null conserva el del método anterior. */
    open fun kindOf(error: Exception): StreamException.Kind? = (error as? StreamException)?.kind

    /** El servidor rechazó el audio que dio este método. */
    open fun onRejected() {}

    /** Cambió la cuenta: se olvida lo que dependía de ella. */
    open fun reset() {}

    /** Deja descansar el método en vez de repetir un fallo en cada canción. */
    protected fun pause() { pausedUntil = System.currentTimeMillis() + PAUSE_MS }

    private companion object { const val PAUSE_MS = 10 * 60_000L }
}
