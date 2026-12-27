package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.streaming.InnerTubeParser
import com.nessunafiore.meisplayer.streaming.YtMusic
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class SearchListsTest {
    private fun item(title: String, id: String) = """{"musicResponsiveListItemRenderer":{
        "thumbnail":{"thumbnails":[{"url":"https://a/b=w60-h60-l90"}]},
        "navigationEndpoint":{"browseEndpoint":{"browseId":"$id"}},
        "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"$title"}]}}},
        {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Álbum"},{"text":" • "},{"text":"2012"}]}}}]}}"""

    @Test
    fun keepsOnlyWhatWasAskedFor() {
        val root = JSONObject("""{"contents":[${item("Ana", "UC1")},${item("Disco", "MPREb_1")},${item("Mezcla", "VLPL1")}]}""")
        val albums = InnerTubeParser.found(root, "MPRE")
        assertEquals(listOf("Disco" to "MPREb_1"), albums.map { it.title to it.browseId })
        assertEquals("Álbum • 2012", albums[0].subtitle)
        assertEquals("https://a/b=w544-h544", albums[0].cover)
        assertEquals(listOf("Ana"), InnerTubeParser.found(root, "UC").map { it.title })
    }

    @Test
    fun findsTheLongListOfAnArtist() {
        val page = JSONObject("""{"a":{"musicShelfRenderer":{"bottomEndpoint":{"browseEndpoint":{"browseId":"VLOLAK1"}}}}}""")
        assertEquals("VLOLAK1", InnerTubeParser.allSongsOf(page))
        assertNull(InnerTubeParser.allSongsOf(JSONObject("""{"a":{"musicShelfRenderer":{"contents":[]}}}""")))
    }

    @Test
    fun keepsOnlyTheDiscsOfAnArtist() {
        fun row(title: String, id: String) = """{"musicCarouselShelfRenderer":{"header":{"musicCarouselShelfBasicHeaderRenderer":{"title":{"runs":[{"text":"$title"}]}}},
            "contents":[{"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"x"}]},"navigationEndpoint":{"browseEndpoint":{"browseId":"$id"}}}}]}}"""
        val page = JSONObject("""{"a":[${row("Álbumes", "MPREb_1")},${row("Singles y EPs", "MPREb_2")},${row("Parecidos", "UC2")}]}""")
        assertEquals(listOf("Álbumes", "Singles y EPs"), InnerTubeParser.discography(page).map { it.title })
    }

    @Test
    fun anAlbumUsesItsOwnCoverAndNotTheArtistPhoto() {
        fun photo(url: String) = "{\"thumbnails\":[{\"url\":\"$url\"}]}"
        val page = JSONObject("{\"musicResponsiveHeaderRenderer\":{\"thumbnail\":${photo("disco")},\"straplineThumbnail\":${photo("artista")}}}")
        assertEquals("disco", InnerTubeParser.header(page).third)
    }

    @Test
    fun mixesBothKindsWithoutLosingAny() {
        assertEquals(listOf("a", "1", "2"), YtMusic.alternate(listOf("a"), listOf("1", "2")))
        assertEquals(listOf("a", "1", "b"), YtMusic.alternate(listOf("a", "b"), listOf("1")))
    }

    /** Red real, solo si MEIS_LIVE=1. */
    @Test
    fun liveArtistOpensItsSongs() {
        assumeTrue(System.getenv("MEIS_LIVE") == "1")
        val http = OkHttpClient()
        fun ask(path: String, extra: String): JSONObject {
            val body = """{"context":{"client":{"clientName":"WEB_REMIX","clientVersion":"1.20250310.01.00","hl":"es","gl":"CO"}},$extra}"""
            val request = Request.Builder().url("https://music.youtube.com/youtubei/v1/$path?prettyPrint=false").header("Origin", "https://music.youtube.com")
                .post(body.toRequestBody("application/json".toMediaType())).build()
            return JSONObject(http.newCall(request).execute().use { it.body!!.string() })
        }
        fun search(filter: String, prefix: String) = InnerTubeParser.found(ask("search", """"query":"enjambre","params":"$filter""""), prefix)
        val artist = search("EgWKAQIgAWoMEA4QChADEAQQCRAF", "UC").first()
        val page = ask("browse", """"browseId":"${artist.browseId}"""")
        val songs = InnerTubeParser.songsFrom(ask("browse", """"browseId":"${InnerTubeParser.allSongsOf(page)}""""))
        val list = search("EgeKAQQoAEABagoQCRAKEAUQAxAE", "VL").first()
        val album = search("EgWKAQIYAWoKEAkQChAFEAMQBA==", "MPRE").first()
        val sizes = listOf(list, album).map { InnerTubeParser.songsFrom(ask("browse", """"browseId":"${it.browseId}"""")).size }
        val sleeve = InnerTubeParser.header(ask("browse", """"browseId":"${album.browseId}"""")).third
        println("LIVE portada ${album.cover} / $sleeve")
        println("LIVE ${artist.title} (${InnerTubeParser.header(page).first}): ${songs.size} canciones, ${songs.first().artist}, ${InnerTubeParser.discography(page).map { it.title to it.cards.size }}; ${list.title}: ${sizes[0]}; ${album.title}: ${sizes[1]}")
        assertTrue(songs.size > 20 && sizes.all { it > 0 })
    }
}
