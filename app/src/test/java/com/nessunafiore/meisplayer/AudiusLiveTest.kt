package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.streaming.audius.AudiusClient
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Red real, solo si MEIS_LIVE=1: catálogo de Audius y lectura del final de cada canción como el reproductor. */
class AudiusLiveTest {
    private val http = OkHttpClient()
    private val audius = AudiusClient(http)

    @Test
    fun catalogAndAudio() = runBlocking<Unit> {
        assumeTrue(System.getenv("MEIS_LIVE") == "1")
        val lists = audius.playlists()
        val opened = audius.collection(AudiusClient.PLAYLIST + lists.first().id, lists.first().title)
        val genre = audius.collection(AudiusClient.GENRE + "Hip-Hop/Rap", "x").tracks
        val found = audius.search("bachata")
        val radio = audius.radio(genre.first())
        println("LIVE listas=${lists.size} pistas=${opened.tracks.size} genero=${genre.size} busqueda=${found.size} radio=${radio.size} descargables=${genre.count { it.downloadable }}")
        assertTrue(opened.tracks.isNotEmpty() && genre.isNotEmpty() && found.isNotEmpty() && radio.size > 10)
        val sample = genre.take(4) + found.take(4) + audius.trending("Latin").take(4)
        val ok = sample.chunked(4).flatMap { group ->
            group.map { t ->
                async(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val s = audius.resolve(t.videoId!!)
                        val from = s.contentLength - 100_000
                        http.newCall(Request.Builder().url(s.url).header("User-Agent", s.userAgent).header("Range", "bytes=$from-").build())
                            .execute().use { r -> check(r.code == 206 && r.body!!.bytes().size == 100_000) { "HTTP ${r.code}" } }
                    }.onFailure { println("LIVE fallo ${t.id} $it") }.isSuccess
                }
            }.awaitAll()
        }
        println("LIVE audio ${ok.count { it }} de ${ok.size}")
        assertTrue(ok.count { it } >= ok.size - 1)
    }
}
