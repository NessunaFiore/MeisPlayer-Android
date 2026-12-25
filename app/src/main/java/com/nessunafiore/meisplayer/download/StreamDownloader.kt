package com.nessunafiore.meisplayer.download

import com.nessunafiore.meisplayer.streaming.StreamResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/** Descarga el audio resuelto por bloques con rango, igual que lo lee el reproductor. No necesita yt-dlp. */
class StreamDownloader(private val resolver: StreamResolver, private val http: OkHttpClient) {

    private fun extension(mime: String) = when {
        mime.contains("mpeg") -> "mp3"
        mime.contains("mp4") -> "m4a"
        else -> "webm"
    }

    suspend fun download(videoId: String, outDir: File, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        var s = resolver.resolve(videoId)
        val file = File(outDir, "$videoId.${extension(s.mime)}")
        var retried = false
        var pos = 0L
        file.outputStream().use { out ->
            while (pos < s.contentLength) {
                val end = minOf(pos + s.chunkBytes, s.contentLength) - 1
                val req = Request.Builder().url(s.url).header("User-Agent", s.userAgent).header("Range", "bytes=$pos-$end").apply { s.headers.forEach { (k, v) -> header(k, v) } }.build()
                http.newCall(req).execute().use { r ->
                    if (r.code == 403 && !retried) {
                        retried = true; resolver.forget(videoId); s = resolver.resolve(videoId); return@use
                    }
                    if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
                    val body = r.body ?: throw IOException("empty")
                    // Se copia por partes: un bloque puede ser la canción entera.
                    val buffer = ByteArray(256 * 1024)
                    val input = body.byteStream()
                    var shown = -1
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n); pos += n
                        val percent = (pos * 100 / s.contentLength).toInt()
                        if (percent >= shown + 5) { shown = percent; onProgress(percent) }
                    }
                }
            }
        }
        file
    }
}
