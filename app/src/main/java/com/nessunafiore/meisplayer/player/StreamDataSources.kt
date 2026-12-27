package com.nessunafiore.meisplayer.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.nessunafiore.meisplayer.streaming.ResolvedStream
import com.nessunafiore.meisplayer.streaming.StreamException
import com.nessunafiore.meisplayer.streaming.StreamResolver
import kotlinx.coroutines.runBlocking

/**
 * Fuente de datos del reproductor. Las pistas locales van por DefaultDataSource; las de streaming
 * (meis://stream/<id>) se resuelven a una URL real y se leen en bloques pequeños, porque googlevideo rechaza
 * los rangos grandes. Todo lo de streaming pasa por la caché LRU (clave estable por videoId).
 */
class StreamDataSources(private val context: Context, private val resolver: StreamResolver, private val cache: AudioCache, private val savedFile: (String) -> String?) {
    /** Lo que ya empezó en línea sigue en línea: el archivo puede tener otro formato. */
    private val online = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun factory(): DataSource.Factory = DataSource.Factory {
        val local = DefaultDataSource.Factory(context).createDataSource()
        val chunked = ChunkedStreamSource(resolver)
        val cached = CacheDataSource.Factory().setCache(cache.cache).setUpstreamDataSourceFactory { chunked }
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR).createDataSource()
        RoutingDataSource(local, cached, ::downloaded)
    }

    private fun downloaded(uri: Uri): Uri? {
        val id = uri.lastPathSegment ?: return null
        if (id in online) return null
        val file = savedFile(id)?.let(Uri::parse)?.takeIf(::readable)
        if (file == null) online.add(id)
        return file
    }

    /** El archivo pudo borrarse desde fuera. */
    private fun readable(file: Uri) = runCatching { context.contentResolver.openAssetFileDescriptor(file, "r")?.use { true } }.getOrNull() == true
}

/** Si ya se probaron todos los métodos, repetirlo entero (lo normal en ExoPlayer son tres veces más) solo alarga la espera. */
class StreamErrorPolicy : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo): Long =
        if (generateSequence<Throwable>(info.exception) { it.cause }.take(8).any { it is StreamException }) C.TIME_UNSET else super.getRetryDelayMsFor(info)
}

/** Elige la fuente según el esquema del URI; una canción ya descargada se lee de su archivo. */
private class RoutingDataSource(private val local: DataSource, private val stream: DataSource, private val downloaded: (Uri) -> Uri?) : DataSource {
    private var active: DataSource = local

    override fun addTransferListener(l: TransferListener) { local.addTransferListener(l); stream.addTransferListener(l) }
    override fun open(spec: DataSpec): Long {
        val file = if (spec.uri.scheme == STREAM_SCHEME) downloaded(spec.uri) else spec.uri
        active = if (file == null) stream else local
        return active.open(if (file == null) spec else spec.withUri(file))
    }
    override fun read(buffer: ByteArray, offset: Int, length: Int) = active.read(buffer, offset, length)
    override fun getUri(): Uri? = active.uri
    override fun getResponseHeaders(): Map<String, List<String>> = active.responseHeaders
    override fun close() = active.close()
}

/** Lee un stream como una sucesión de rangos acotados y renueva la URL si caduca a mitad (403). */
private class ChunkedStreamSource(private val resolver: StreamResolver) : DataSource {
    private var upstream: DefaultHttpDataSource? = null
    private var stream: ResolvedStream? = null
    private var videoId = ""
    private var original: Uri? = null
    private var position = 0L
    private var end = 0L
    private var chunkRemaining = 0L
    private var retries = 0
    private val listeners = ArrayList<TransferListener>()

    override fun addTransferListener(l: TransferListener) { listeners.add(l) }

    override fun open(spec: DataSpec): Long {
        original = spec.uri
        videoId = spec.uri.lastPathSegment ?: throw java.io.IOException("id")
        val s = runBlocking { resolver.resolve(videoId) }
        stream = s
        position = spec.position
        end = if (spec.length == C.LENGTH_UNSET.toLong()) s.contentLength else minOf(s.contentLength, spec.position + spec.length)
        retries = 0
        chunkRemaining = 0
        return end - position
    }

    private fun openChunk() {
        val s = stream ?: return
        val length = minOf(s.chunkBytes, end - position)
        val src = DefaultHttpDataSource.Factory().setUserAgent(s.userAgent).setDefaultRequestProperties(s.headers).setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000).setReadTimeoutMs(20_000).createDataSource()
        listeners.forEach(src::addTransferListener)
        try {
            com.nessunafiore.meisplayer.streaming.StreamLog.timed("  audio desde $position") { src.open(DataSpec.Builder().setUri(s.url).setPosition(position).setLength(length).setKey("yt:$videoId").build()) }
        } catch (e: HttpDataSource.InvalidResponseCodeException) {
            src.close()
            // La URL pudo caducar: se pide otra una sola vez.
            if (e.responseCode == 403 && retries < 2) {
                retries++
                resolver.forget(videoId)
                stream = runBlocking { resolver.resolve(videoId) }
                return openChunk()
            }
            throw e
        }
        upstream = src
        chunkRemaining = length
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (position >= end) return C.RESULT_END_OF_INPUT
        if (chunkRemaining == 0L) { upstream?.close(); upstream = null; openChunk() }
        val n = upstream?.read(buffer, offset, minOf(length.toLong(), chunkRemaining).toInt()) ?: C.RESULT_END_OF_INPUT
        if (n == C.RESULT_END_OF_INPUT) { chunkRemaining = 0; return if (position >= end) n else read(buffer, offset, length) }
        position += n; chunkRemaining -= n
        return n
    }

    override fun getUri(): Uri? = original
    override fun close() { upstream?.close(); upstream = null; stream = null }
}
