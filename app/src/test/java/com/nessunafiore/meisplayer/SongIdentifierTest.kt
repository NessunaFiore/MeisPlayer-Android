package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.download.SongIdentifier
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.DetectedSong
import com.nessunafiore.meisplayer.streaming.InnerTubeParser
import com.nessunafiore.meisplayer.streaming.VideoMusic
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test

class SongIdentifierTest {
    private fun song(title: String, artist: String, seconds: Long) = Track.stream(title + artist, title, artist, "Disco", seconds * 1000, "https://yt3.googleusercontent.com/a=w544-h544")
    private fun pick(title: String, channel: String, seconds: Long, vararg found: Track) = SongIdentifier.pick(title, channel, seconds * 1000, found.toList())

    @Test
    fun recognisesLyricAndOfficialVideos() {
        val studio = song("Luz de Abril", "Ana", 202); val live = song("Luz de Abril (En Vivo)", "Ana", 230)
        val info = pick("Ana - Luz de Abril (Letra / Lyrics)", "Letras MX", 209, live, studio)!!
        assertEquals(listOf("Luz de Abril", "Ana", "Disco", "https://yt3.googleusercontent.com/a=w1000-h1000-l90-rj"), listOf(info.title, info.artist, info.album, info.cover))
        assertEquals("Luz de Abril", pick("Luz de Abril (Video Oficial)", "Ana", 260, studio)?.title)
        assertEquals("Luz de Abril (En Vivo)", pick("Ana - Luz de Abril en vivo", "Letras MX", 231, studio, live)?.title)
        assertEquals("Luz de Abril (En Vivo)", pick("Ana - Luz de Abril (Letra)", "Letras MX", 231, live)?.title)
    }

    @Test
    fun doesNotGuess() {
        val studio = song("Luz de Abril", "Ana", 202)
        assertNull(pick("Ana - Luz de Abril (Remix)", "DJ X", 202, studio))
        assertNull(pick("Luz de Abril letra", "Letras MX", 202, studio))
        assertNull(pick("Ana - Luz de Abril 1 hora", "Letras MX", 3600, studio))
        assertNull(pick("Ana - Luz de Abril (Letra)", "Letras MX", 202, song("Luz de Abril (Karaoke)", "Ana", 202)))
    }

    @Test
    fun coversKeepTheirSinger() {
        val studio = song("Luz de Abril", "Ana", 202)
        val cover = pick("Luz de Abril - Ana (Cover español)", "Beto Canta", 190, studio)!!
        assertEquals(listOf("Luz de Abril (Cover)", "Beto Canta"), listOf(cover.title, cover.artist))
        val own = pick("Luz de Abril - Ana (Cover)", "Beto Canta", 190, studio, song("Luz de Abril", "Beto Canta", 191))!!
        assertEquals(listOf("Luz de Abril", "Beto Canta"), listOf(own.title, own.artist))
        assertNull(pick("Luz de Abril cover", "Beto Canta", 190, studio))
    }

    @Test
    fun detectedSongWinsOverTheVideoTitle() {
        val card = """{"title":"Luz de Abril","subtitle":"Ana","secondarySubtitle":{"content":"Disco"},"image":{"sources":[{"url":"https://yt3.googleusercontent.com/a"}]}}"""
        val root = JSONObject("""{"a":[{"videoAttributeViewModel":{"title":"Ana","subtitle":""}},{"videoAttributeViewModel":$card}]}""")
        val song = VideoMusic.parse(root).single()
        val listed = listOf(song("Luz de Abril", "Ana", 202))
        fun from(title: String, seconds: Long) = SongIdentifier.fromDetected(title, "Beto Canta", seconds * 1000, song, listed)
        assertEquals(SongIdentifier.Info("Luz de Abril", "Ana", "Disco", "https://yt3.googleusercontent.com/a=w1000-h1000-l90-rj", false), from("mi canción favorita 💔", 205))
        assertEquals("Luz de Abril (Slowed)", from("abril slowed", 250)?.title)
        assertEquals("Beto Canta", from("Luz de Abril - Ana (cover)", 205)?.artist)
        assertNull(from("Luz de Abril 1 hora", 3600))
        val many = SongIdentifier({ listed }, { listOf(song, DetectedSong("Otra", "Eva", "B", null)) })
        assertNull(runBlocking { many.identify("v", "Mix", "Beto", 900_000) })
    }

    /** Red real, solo si MEIS_LIVE=1: videos reales de letra, oficiales y covers. */
    @Test
    fun liveVideos() {
        assumeTrue(System.getenv("MEIS_LIVE") == "1")
        val http = OkHttpClient()
        val identifier = SongIdentifier({ q ->
            val body = JSONObject("""{"context":{"client":{"clientName":"WEB_REMIX","clientVersion":"1.20250310.01.00","hl":"en","gl":"US"}},"params":"EgWKAQIIAWoMEA4QChADEAQQCRAF"}""").put("query", q)
            val req = Request.Builder().url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false").header("Origin", "https://music.youtube.com")
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            InnerTubeParser.songsFrom(JSONObject(http.newCall(req).execute().use { it.body!!.string() }))
        }, VideoMusic(http)::of)
        for ((id, title, channel, s) in listOf(
            Video("XE_G9V1QwoY", "Dulce soledad - Enjambre [Lyrics]", "Sadness", 225),
            Video("LoUgRNpEgKE", "Dulce Soledad", "Enjambre", 231),
            Video("oP2NTYFt22Q", "Ramona - Vete con él // letra", "V A I N I L L A", 228),
            Video("ibzw7FSOkWY", "\"Cure for me\" Versión en español [Cover]", "Abi in the Melody", 211),
            Video("rChu78q-RDs", "Cure for me. AURORA. cover en español por Kiny", "Kiny", 203),
            Video("Pe91xFyE8p4", "Creep - Radiohead [Cover / Hoppipolla] »Sub, Español« *LIVE*", "Saranghae Army", 351),
            Video("C1We0vPg6Us", "Cover de Creep que no sabías que necesitabas", "lilyrics ♡", 358),
            Video("ij1-jhiKa64", "Ya Superame - Grupo Firme (LETRA)", "ANRUBMUSIC", 201),
            Video("XwxLwG2_Sxk", "The Weeknd - Blinding Lights (Lyrics)", "7clouds", 200),
            Video("GmxkNB-QihI", "título inventado", "canal cualquiera", 0),
            Video("OvzYTaegMRc", "otro nombre slowed", "canal cualquiera", 0),
            Video("VeOhOQ2o914", "sad song lyrics", "canal", 0),
        )) println("LIVE $title [$channel] => " + runBlocking { identifier.identify(id, title, channel, s * 1000L) }?.let { "${it.title} | ${it.artist} | ${it.album} | ${it.cover?.let { u -> http.newCall(Request.Builder().url(u).build()).execute().use { r -> r.header("Content-Type") + " " + r.body!!.bytes().size } }}" })
    }

    private data class Video(val id: String, val title: String, val channel: String, val seconds: Int)
}
