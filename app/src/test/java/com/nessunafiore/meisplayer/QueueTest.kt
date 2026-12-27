package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.link.LinkTrack
import com.nessunafiore.meisplayer.online.Ask
import com.nessunafiore.meisplayer.player.QueueShuffleOrder
import com.nessunafiore.meisplayer.spotify.SpotifyPublic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueTest {
    private fun QueueShuffleOrder.line() = generateSequence(firstIndex) { getNextIndex(it).takeIf { n -> n >= 0 } }.toList()

    @Test fun `en aleatorio lo añadido suena a continuación`() {
        val order = QueueShuffleOrder(listOf(2, 0, 3, 1)) { 0 }
        // Dos canciones detrás de la que suena (0): pasan a ser 1 y 2.
        assertEquals(listOf(4, 0, 1, 2, 5, 3), (order.cloneAndInsert(1, 2) as QueueShuffleOrder).line())
        // Al final de la cola, detrás de una que aún no suena.
        assertEquals(listOf(2, 0, 3, 4, 1), (order.cloneAndInsert(4, 1) as QueueShuffleOrder).line())
    }

    @Test fun `en aleatorio nada se añade entre lo que ya sonó`() {
        val order = QueueShuffleOrder(listOf(3, 2, 0, 1)) { 1 }
        assertEquals(listOf(3, 2, 0, 1, 4), (order.cloneAndInsert(4, 1) as QueueShuffleOrder).line())
        assertEquals(listOf(2, 0, 1), (order.cloneAndRemove(2, 3) as QueueShuffleOrder).line())
        assertEquals((0..9).toSet(), (order.cloneAndClear().cloneAndInsert(0, 10) as QueueShuffleOrder).line().toSet())
    }

    @Test fun `una lista larga viaja en mensajes pequeños`() {
        val tracks = List(100) { LinkTrack("Canción $it", listOf("Artista".repeat(8)), null, 1000, null, null) }
        val messages = Ask.addAll(tracks).map { it.toJson() }
        assertTrue(messages.all { it.getString("t") == "addMany" && it.toString().toByteArray().size < 4096 })
        assertEquals(100, messages.sumOf { it.getJSONArray("tracks").length() })
        assertEquals("add", Ask.addAll(tracks.take(1)).single().toJson().getString("t"))
    }

    @Test fun `lee un enlace público de Spotify`() {
        assertEquals("playlist" to "37i9dQZF1DXcBWIGoYBM5M", SpotifyPublic.parse("https://open.spotify.com/intl-es/playlist/37i9dQZF1DXcBWIGoYBM5M?si=x"))
        assertNull(SpotifyPublic.parse("https://open.spotify.com/artist/37i9dQZF1DXcBWIGoYBM5M"))
        val html = """<script id="__NEXT_DATA__" type="application/json">{"props":{"pageProps":{"state":{"data":{"entity":{"name":"Mix","trackList":[{"title":"Uno","subtitle":"Ana,\u00a0Beto","duration":1000},{"title":""}]}}}}}}</script>"""
        val found = SpotifyPublic.page(html, "playlist")
        assertEquals("Mix", found.name)
        assertEquals(listOf("Uno" to "Ana"), found.tracks.map { it.title to it.artist })
    }
}
