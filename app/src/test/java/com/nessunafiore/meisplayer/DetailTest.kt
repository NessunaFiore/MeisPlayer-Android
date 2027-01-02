package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.core.util.formatLength
import com.nessunafiore.meisplayer.data.library.Group
import com.nessunafiore.meisplayer.feature.library.AutoList
import com.nessunafiore.meisplayer.feature.library.EntryType
import com.nessunafiore.meisplayer.feature.library.GroupKind
import com.nessunafiore.meisplayer.feature.library.LibraryEntry
import com.nessunafiore.meisplayer.feature.library.ListSource
import com.nessunafiore.meisplayer.feature.library.arrange
import com.nessunafiore.meisplayer.feature.library.largeCover
import com.nessunafiore.meisplayer.feature.library.optionsOf
import com.nessunafiore.meisplayer.feature.library.playsFrom
import com.nessunafiore.meisplayer.feature.player.destinations
import com.nessunafiore.meisplayer.feature.player.listLink
import com.nessunafiore.meisplayer.feature.player.listText
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** La biblioteca en una sola lista, la página de un álbum o playlist y el selector de playlists. */
class DetailTest {
    private fun entry(key: String, title: String, type: EntryType = EntryType.PLAYLIST) = LibraryEntry(key, title, "", null, null, type) {}
    private fun online(id: String) = Track(id, "Canción $id", "Artista", videoId = id)
    private fun local(id: String) = Track(id, "Canción $id", "Artista", uri = "content://$id")
    private val favorites = Playlist(1, "Favoritos", 2, isFavorites = true)
    private val mine = Playlist(2, "Mía", 3)
    private val album = Playlist(3, "Disco", 4, source = "MPREb_1")
    private val imported = Playlist(4, "Traída", 5, source = "VLPL1")
    private val lists = listOf(mine, favorites, album, imported)

    @Test
    fun pinnedGoFirstAndTheRestMixesByName() {
        val shown = arrange(
            listOf(entry("auto:LOCAL", "Local"), entry("auto:YOUTUBE", "YouTube"), entry("z", "Zeta")),
            listOf(entry("b", "banda", EntryType.ARTIST), entry("z", "Zeta"), entry("a2", "Árbol", EntryType.ALBUM), entry("a1", "Abeja")),
        )
        assertEquals(listOf("auto:LOCAL", "auto:YOUTUBE", "z", "a1", "a2", "b"), shown.map { it.key })
        assertTrue(shown.take(3).all { it.badge != null })
    }

    /** Dos claves iguales cerrarían la app al dibujar la lista. */
    @Test
    fun noEntryIsRepeated() = assertEquals(listOf("x", "y"), arrange(listOf(entry("x", "X"), entry("x", "X")), listOf(entry("y", "Y"), entry("y", "Y"))).map { it.key })

    @Test
    fun albumsAreNotADestination() = assertEquals(listOf(1L, 2L, 4L), destinations(lists).map { it.id })

    @Test
    fun aListIsPlayingOnlyIfAllOfItIsQueued() {
        val a = online("a"); val b = online("b"); val c = online("c")
        assertTrue(playsFrom(b, listOf(b, a), listOf(a, b)))
        assertFalse(playsFrom(a, listOf(a), listOf(a, b)))
        assertFalse(playsFrom(c, listOf(a, b, c), listOf(a, b)))
        assertFalse(playsFrom(null, emptyList(), emptyList()))
    }

    @Test
    fun onlyTheUsersPlaylistsCanBeEdited() {
        fun options(list: Playlist) = optionsOf(ListSource.Saved(list.id, list.name), lists)
        assertTrue(options(mine).editable); assertTrue(options(imported).editable)
        assertFalse(options(favorites).editable); assertFalse(options(album).editable)
        assertEquals(true, options(album).kept); assertNull(options(mine).kept)
        val auto = optionsOf(ListSource.Auto(AutoList.LOCAL, "Local", listOf(local("a"))), lists)
        assertFalse(auto.editable); assertNull(auto.kept); assertFalse(auto.downloadable); assertTrue(auto.sortable)
    }

    @Test
    fun anOnlineListKnowsIfItIsSaved() {
        assertEquals(true, optionsOf(ListSource.Remote("VLPL1", "Traída"), lists).kept)
        assertEquals(false, optionsOf(ListSource.Remote("VLPL2", "Otra"), lists).kept)
        assertNull(optionsOf(ListSource.Remote("VLPL2", "Otra"), lists, inLibrary = true).kept)
        assertNull(optionsOf(ListSource.Remote("UC1", "Artista"), lists).kept)
    }

    @Test
    fun downloadIsOfferedOnlyWithSomethingToDownload() {
        fun group(vararg tracks: Track) = ListSource.Grouped(GroupKind.ALBUM, Group("k", "Disco", "", null, tracks.toList()))
        assertFalse(optionsOf(group(local("a")), lists).downloadable)
        assertTrue(optionsOf(group(local("a"), online("b")), lists).downloadable)
    }

    @Test
    fun linksPointToTheRightPlace() {
        assertEquals("https://music.youtube.com/browse/MPREb_1", listLink("MPREb_1"))
        assertEquals("https://music.youtube.com/playlist?list=PL1", listLink("VLPL1"))
        assertEquals("https://open.spotify.com/playlist/9", listLink("spotify:9"))
        assertNull(listLink("wrapped:2026")); assertNull(listLink(null))
    }

    /** La ruta de un archivo del teléfono no se comparte. */
    @Test
    fun aListWithoutLinkIsSharedAsText() {
        val text = listText("Mía", listOf(local("a"), online("b"))) { "más $it" }
        assertTrue(text.startsWith("Mía\n• Canción a — Artista")); assertTrue("watch?v=b" in text); assertFalse("content://" in text)
        assertTrue(listText("Mía", List(60) { local("$it") }) { "más $it" }.endsWith("más 10"))
    }

    @Test
    fun lengths() {
        assertEquals("25 s", formatLength(25_000))
        assertEquals("3 min", formatLength(3 * 60_000L)); assertEquals("1 h 5 min", formatLength(65 * 60_000L)); assertEquals("2 h +", formatLength(120 * 60_000L, partial = true))
    }

    @Test
    fun onlyYoutubeThumbnailsGrow() {
        assertEquals("https://x/a=w1080-h1080", largeCover("https://x/a=w544-h544"))
        assertEquals("https://x/a.jpg", largeCover("https://x/a.jpg")); assertNull(largeCover(null))
    }

    @Test
    fun albumsAndPlaylistsHideTheAppHeader() {
        assertTrue(Route.PlaylistDetail(1, "a").immersive); assertTrue(Route.Auto(AutoList.LOCAL).immersive)
        assertTrue(Route.Collection("MPRE1", "a").immersive); assertTrue(Route.LocalGroup(GroupKind.ALBUM, "k").immersive)
        assertFalse(Route.Collection("UC1", "a").immersive); assertFalse(Route.LocalGroup(GroupKind.ARTIST, "k").immersive); assertFalse(Route.Search.immersive)
    }
}
