package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.audius.AudiusParser
import com.nessunafiore.meisplayer.taste.TasteEngine
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TasteEngineTest {
    private fun track(id: String, artist: String) = Track(id, id, artist)

    @Test
    fun genresCombineChoiceAndPlays() {
        assertEquals(listOf("Rock", "Latin", "Jazz"), TasteEngine.topGenres(setOf("Latin"), mapOf("Rock" to 9, "Jazz" to 2, "Pop" to 1)))
        assertEquals(3, TasteEngine.topGenres(emptySet(), emptyMap()).size)
    }

    @Test
    fun mixInterleavesSkipsHeardAndLimitsArtists() {
        val a = listOf(track("a1", "Ana"), track("a2", "Ana"), track("a3", "Ana"))
        val b = listOf(track("b1", "Beto"), track("a1", "Ana"), track("b2", "Beto"))
        assertEquals(listOf("a1", "a2", "b2"), TasteEngine.mix(listOf(a, b), setOf("b1"), 10).map { it.id })
        assertEquals(1, TasteEngine.mix(listOf(a, b), emptySet(), 1).size)
    }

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
}
