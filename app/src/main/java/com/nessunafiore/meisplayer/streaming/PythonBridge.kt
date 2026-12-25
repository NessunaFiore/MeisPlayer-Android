package com.nessunafiore.meisplayer.streaming

import android.content.Context
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import com.nessunafiore.meisplayer.core.security.SecretVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.function.IntConsumer

/** Puente a yt-dlp y mutagen (Python embebido con Chaquopy). Arranca solo la primera vez que hace falta. */
class PythonBridge(private val context: Context, private val vault: SecretVault) {
    private fun module(name: String): PyObject {
        if (!Python.isStarted()) Python.start(AndroidPlatform(context))
        return Python.getInstance().getModule(name)
    }

    /** Escribe las cookies descifradas en un archivo temporal que se borra siempre al terminar. */
    private suspend fun <T> withCookieFile(block: suspend (String?) -> T): T {
        val text = vault.get(SecretVault.COOKIES) ?: return block(null)
        val f = File.createTempFile("ck", ".txt", context.cacheDir)
        return try {
            f.writeText(text)
            block(f.absolutePath)
        } finally {
            f.delete()
        }
    }

    suspend fun streamUrl(videoId: String): String = withContext(Dispatchers.IO) {
        withCookieFile { ck -> module("meis.resolve").callAttr("stream_url", videoId, ck).toString() }
    }

    suspend fun download(videoId: String, outDir: File, quality: String, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            withCookieFile { ck ->
                val cb = IntConsumer { onProgress(it) }
                File(module("meis.download").callAttr("download", videoId, outDir.absolutePath, quality, ck, cb).toString())
            }
        }

    suspend fun tag(file: File, title: String, artist: String, album: String, cover: ByteArray?, lyrics: String?) =
        withContext(Dispatchers.IO) {
            module("meis.tagging").callAttr("tag", file.absolutePath, title, artist, album, cover, lyrics)
        }

    suspend fun ytdlpVersion(): String = withContext(Dispatchers.IO) { module("meis.resolve").callAttr("version").toString() }
}
