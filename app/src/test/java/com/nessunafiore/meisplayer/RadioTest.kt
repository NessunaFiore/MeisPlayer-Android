package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.InnerTubeParser
import com.nessunafiore.meisplayer.streaming.Radio
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioTest {
    @Test
    fun offlineRadioStartsWithTheSameArtistAndSkipsTheSong() {
        val seed = Track("1", "a", "Ana")
        val songs = listOf(seed, Track("2", "b", "Beto"), Track("3", "c", "ana"), Track("4", "d", "Caro"))
        val radio = Radio.offline(seed, songs)
        assertEquals("3", radio.first().id)
        assertEquals(setOf("2", "3", "4"), radio.map { it.id }.toSet())
        assertTrue(Radio.offline(seed, listOf(seed)).isEmpty())
    }

    @Test
    fun accountPlaylistsIgnoreItemsWithoutAList() {
        fun item(title: String, nav: String) = """{"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"$title"}]},"navigationEndpoint":{$nav}}}"""
        val root = JSONObject("""{"items":[${item("Nueva", "\"createPlaylistEndpoint\":{}")},${item("Mi lista", "\"browseEndpoint\":{\"browseId\":\"VLPL1\"}")},${item("Artista", "\"browseEndpoint\":{\"browseId\":\"UC1\"}")}]}""")
        assertEquals(listOf("Mi lista" to "VLPL1"), InnerTubeParser.playlists(root).map { it.title to it.browseId })
    }
}
