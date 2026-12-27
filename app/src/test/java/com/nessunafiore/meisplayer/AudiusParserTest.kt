package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.audius.AudiusParser
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudiusParserTest {
    @Test
    fun audiusTracksKeepTheirSourceAndGatedOnesAreDropped() {
        val json = """{"data":[{"id":"Ab1","title":"T","duration":10,"genre":"Latin","is_downloadable":false,"user":{"id":"u","name":"Ana"},"permalink":"/ana/t"},
            {"id":"Zz2","title":"X","is_stream_gated":true}]}"""
        val t = AudiusParser.tracks(JSONObject(json)).single()
        val back = Track.fromJson(t.toJson())!!
        assertEquals(t, back)
        assertTrue(back.isAudius && back.isStream && !back.downloadable)
        assertNull(back.youtubeId)
        assertEquals("https://audius.co/ana/t", back.link)
    }

    @Test
    fun homeReadsTheNextPageToken() {
        val page = JSONObject("""{"a":[{"nextContinuationData":{"continuation":"tok"}}]}""")
        assertEquals("tok", com.nessunafiore.meisplayer.streaming.InnerTubeParser.continuation(page))
        assertNull(com.nessunafiore.meisplayer.streaming.InnerTubeParser.continuation(JSONObject("{}")))
    }

    @Test
    fun yourArtistsStartWithTheMostPlayedAndAddTheLibrary() {
        fun t(id: String, artist: String) = Track(id, id, artist)
        val library = listOf(t("1", "ana"), t("2", "Carla"), t("3", "Dora"), t("4", "Dora"), t("5", ""))
        val found = com.nessunafiore.meisplayer.taste.TopArtists.of(listOf(t("a", "Ana"), t("b", "Beto")), library)
        assertEquals(listOf("Ana", "Beto", "Dora", "Carla"), found.map { it.artist })
    }
}
