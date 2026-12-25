package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.streaming.StreamResolver
import com.nessunafiore.meisplayer.streaming.WatchPageClient
import com.nessunafiore.meisplayer.streaming.method.PageMethod
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Prueba con red real, solo si MEIS_LIVE=1: resuelve varias canciones y lee su audio en bloques como la app. */
class WatchPageLiveTest {
    @Test
    fun resolveAndRead() {
        assumeTrue(System.getenv("MEIS_LIVE") == "1")
        val http = OkHttpClient()
        val resolver = StreamResolver(listOf(PageMethod(WatchPageClient(http))))
        for (id in listOf("4NRXx6U8ABQ", "kJQP7kiw5Fk", "JGwWNGJdvx8", "9bZkp7q19f0", "fJ9rUzIMcZQ", "hT_nvWreIhg")) {
            val started = System.nanoTime()
            var resolved = 0L
            val result = runCatching {
                val s = runBlocking { resolver.resolve(id) }
                resolved = (System.nanoTime() - started) / 1_000_000
                var pos = 0L
                while (pos < s.contentLength) {
                    val end = minOf(pos + s.chunkBytes, s.contentLength) - 1
                    val req = Request.Builder().url(s.url).header("User-Agent", s.userAgent).header("Range", "bytes=$pos-$end").build()
                    http.newCall(req).execute().use { r ->
                        check(r.isSuccessful) { "HTTP ${r.code} en $pos" }
                        pos += r.body!!.bytes().size
                    }
                }
                "ok, $pos bytes"
            }
            println("LIVE $id resuelto en $resolved ms, ${result.getOrElse { it.toString() }}")
        }
    }
}
