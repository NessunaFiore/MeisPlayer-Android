package com.nessunafiore.meisplayer.streaming

import com.nessunafiore.meisplayer.streaming.method.StreamMethod
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

class ResolvedStream(
    val url: String,
    val expiresAtMs: Long,
    val contentLength: Long,
    val mime: String,
    val userAgent: String,
    val chunkBytes: Long,
    val headers: Map<String, String> = emptyMap(),
)

/** Motivo por el que una canción no se pudo reproducir; la interfaz lo muestra como aviso. */
class StreamException(val kind: Kind) : IOException(kind.name) {
    enum class Kind { BOT_CHECK, UNPLAYABLE, NETWORK, UNKNOWN }
}

/** Caducidad que googlevideo escribe en la propia URL. */
internal fun expiryOf(url: String): Long {
    val sec = Regex("[?&]expire=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()
    return if (sec != null) sec * 1000 else System.currentTimeMillis() + 3 * 3600_000
}

/**
 * Consigue el audio de una canción: primero la caché de URL y luego cada [StreamMethod] en el orden recibido.
 * Las URL caducan y googlevideo solo sirve rangos pequeños, por eso se devuelve también el tamaño y el
 * tamaño de bloque. Los fallos se publican en [failures] para avisar al usuario.
 */
class StreamResolver(private val methods: List<StreamMethod>) {
    /** Fallo para avisar; [detail] resume qué respondió cada método, sin direcciones ni datos de la cuenta. */
    class Failure(val kind: StreamException.Kind, val detail: String)

    private val cache = ConcurrentHashMap<String, ResolvedStream>()
    private val _failures = MutableSharedFlow<Failure>(extraBufferCapacity = 4)
    val failures: SharedFlow<Failure> = _failures.asSharedFlow()

    suspend fun resolve(videoId: String): ResolvedStream {
        cache[videoId]?.takeIf { it.expiresAtMs > System.currentTimeMillis() + MARGIN_MS }?.let { return it }
        var kind = StreamException.Kind.UNKNOWN
        val trace = StreamTrace()
        for (method in methods) {
            if (!method.handles(videoId) || !method.available) continue
            try {
                return StreamLog.timed(method.name) { method.resolve(videoId) }.also { cache[videoId] = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                trace.add(method.name, e)
                method.kindOf(e)?.let { kind = it }
            }
            coroutineContext.ensureActive()
        }
        _failures.tryEmit(Failure(kind, trace.toString()))
        throw StreamException(kind)
    }

    /** El servidor rechazó el audio: ni la URL ni la identidad que la dio sirven ya. */
    fun forget(videoId: String) {
        cache.remove(videoId)
        methods.filter { it.handles(videoId) }.forEach { it.onRejected() }
    }

    fun clear() { cache.clear(); methods.forEach { it.reset() } }

    private companion object { const val MARGIN_MS = 120_000L }
}
