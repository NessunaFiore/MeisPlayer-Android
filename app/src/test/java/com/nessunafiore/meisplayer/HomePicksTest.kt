package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.data.library.Group
import com.nessunafiore.meisplayer.data.pins.Pin
import com.nessunafiore.meisplayer.data.pins.PinKind
import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.streaming.Card
import com.nessunafiore.meisplayer.taste.AlbumPick
import com.nessunafiore.meisplayer.taste.HomePicks
import com.nessunafiore.meisplayer.taste.Recommendations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePicksTest {
    private fun songs(prefix: String, count: Int) = List(count) { Track.stream("$prefix$it", "$prefix$it", "Ana", "", 0, null) }

    @Test
    fun quickPicksMixTheThreeSources() {
        val quick = HomePicks.quick(songs("r", 20), songs("p", 20), songs("s", 20))
        assertEquals(listOf("r0", "p0", "s0", "r1", "p1", "s1", "r2", "p2", "s2", "r3"), quick.map { it.title })
    }

    @Test
    fun quickPicksNeverRepeatASong() {
        val one = Track.stream("x", "Luna", "Ana", "", 0, null)
        val file = Track("local:1", "Luna", "Ana", uri = "content://1")
        assertEquals(listOf("x", "r1"), HomePicks.quick(listOf(one) + songs("r", 2).drop(1), listOf(file, one), listOf(one)).map { it.videoId })
        assertTrue(HomePicks.quick(emptyList(), emptyList(), emptyList()).isEmpty())
    }

    @Test
    fun aShortSourceLeavesItsPlaceToTheOthers() = assertEquals(10, HomePicks.quick(songs("r", 1), emptyList(), songs("s", 20)).size)

    @Test
    fun albumsComeFromTheFavoriteArtistsFirst() {
        fun group(title: String, artist: String) = Group("album:$title:$artist", title, artist, null, emptyList())
        val saved = Playlist(4, "Mar", 9, source = "MPREb_4", artist = "Bea")
        val albums = HomePicks.albums(
            listOf("Ana", "Bea"), listOf(saved), listOf(group("Otro", "Nadie"), group("Cielo", "Ana, Leo")),
            listOf(AlbumPick.Online("MPREb_1", "cielo", "Ana", null), AlbumPick.Online("MPREb_2", "Sol", "Ana", null)), listOf(AlbumPick.Online("MPREb_3", "Nuevo", "Eva", null)),
        )
        assertEquals(listOf("Cielo", "Nuevo", "Mar", "Sol"), albums.map { it.title })
    }

    @Test
    fun onlyAlbumCardsAreAlbums() {
        fun card(id: String, detail: String) = Card("Disco", detail, null, null, id, null)
        assertEquals("Ana", HomePicks.online(card("MPREb_1", "Álbum • Ana"))?.artist)
        assertEquals("Bea", HomePicks.online(card("MPREb_1", "2020"), "Bea")?.artist)
        assertNull(HomePicks.online(card("VLPL1", "Playlist • Ana")))
    }

    @Test
    fun recommendationsSurviveARestart() {
        val saved = Recommendations(songs("s", 2), listOf(AlbumPick.Online("MPREb_1", "Sol", "Ana", null)), listOf("Ana"), at = 5)
        assertEquals(saved, Recommendations.fromJson(saved.toJson()))
        assertEquals(Recommendations(), Recommendations.fromJson("roto"))
        assertEquals(Recommendations(), Recommendations.fromJson(null))
    }

    @Test
    fun pinsSurviveARestart() {
        val pins = listOf(Pin.of(songs("s", 1)[0]), Pin(PinKind.ALBUM, "yt:MPREb_1", "Sol", "Ana"), Pin(PinKind.ARTIST, "yt:UC1", "Ana", cover = "https://a"))
        assertEquals(pins, Pin.decode(Pin.encode(pins)))
        assertEquals(listOf("yt:UC1"), Pin.decode("""[{"kind":"FUTURO","ref":"x"},{"kind":"ARTIST","ref":"yt:UC1","title":"Ana"}]""").map { it.ref })
        assertTrue(Pin.decode("roto").isEmpty())
    }
}
