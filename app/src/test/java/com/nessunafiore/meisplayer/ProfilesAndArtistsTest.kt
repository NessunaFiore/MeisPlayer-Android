package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.account.Profile
import com.nessunafiore.meisplayer.artists.ArtistNames
import com.nessunafiore.meisplayer.artists.ArtistResult
import com.nessunafiore.meisplayer.streaming.InnerTubeParser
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

class ProfilesAndArtistsTest {
    @Test
    fun readsMainAndBrandChannels() {
        val root = JSONObject(
            """{"contents":[{"accountItem":{"accountName":{"simpleText":"Ana"},"isSelected":true,"serviceEndpoint":{"supportedTokens":[]},
            "accountPhoto":{"thumbnails":[{"url":"//a/s"},{"url":"//a/b"}]}}},
            {"accountItem":{"accountName":{"runs":[{"text":"Ana Música"}]},"serviceEndpoint":{"supportedTokens":[{"pageIdToken":{"pageId":"123"}}]}}}]}""",
        )
        val found = Profile.parse(root)
        assertEquals(listOf("" to "Ana", "123" to "Ana Música"), found.map { it.id to it.name })
        assertEquals("https://a/b", found[0].photo)
        assertEquals(found[1], Profile.fromJson(found[1].toJson()))
    }

    @Test
    fun picksTheArtistAndNotALookalike() {
        val found = listOf(ArtistResult("Ana Maria Cover Band", "", "x"), ArtistResult("Ana-María", "", "y"))
        assertEquals("y", ArtistNames.pick("ana maría", found))
        assertEquals("y", ArtistNames.pick("Ana María feat. Beto", found))
        assertNull(ArtistNames.pick("Beto", found))
        assertEquals("Ana", ArtistNames.main("Ana, Beto"))
    }

    /** Red real, solo si MEIS_LIVE=1. */
    @Test
    fun liveArtistPhotos() {
        assumeTrue(System.getenv("MEIS_LIVE") == "1")
        val names = listOf("Ramona", "Enjambre", "Grupo Firme", "AURORA")
        for (n in names) {
            val body = JSONObject("""{"context":{"client":{"clientName":"WEB_REMIX","clientVersion":"1.20250310.01.00","hl":"en","gl":"US"}},"params":"EgWKAQIgAWoMEA4QChADEAQQCRAF"}""").put("query", n)
            val req = Request.Builder().url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false").header("Origin", "https://music.youtube.com")
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            val http = OkHttpClient()
            val found = InnerTubeParser.artists(JSONObject(http.newCall(req).execute().use { it.body!!.string() }))
            val photo = ArtistNames.pick(n, found)
            assertTrue(n, photo != null)
            val bytes = http.newCall(Request.Builder().url(photo!!).build()).execute().use { check(it.isSuccessful); it.body!!.bytes().size }
            println("LIVE $n ${found.size} resultados, foto de $bytes bytes")
        }
    }
}
