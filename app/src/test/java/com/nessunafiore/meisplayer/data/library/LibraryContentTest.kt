package com.nessunafiore.meisplayer.data.library

import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryContentTest {
    private fun file(id: Int, title: String, artist: String, album: String = "", folder: String = "Music") =
        Track("local:$id", title, artist, album, uri = "content://$id", folder = folder)
    private fun online(id: String, title: String, artist: String) = Track.stream(id, title, artist, "", 0, null)

    @Test
    fun aDownloadedSongIsNotRepeated() {
        val all = mergeTracks(listOf(file(1, "Luna", "Ana")), listOf(online("a", "luna ", "Ana - Topic"), online("b", "Sol", "Ana"), online("b", "Sol", "Ana")))
        assertEquals(listOf("local:1", "ytmusic:b"), all.map { it.id })
    }

    @Test
    fun differentVersionsAndNamelessFilesStay() {
        val all = mergeTracks(
            listOf(file(1, "Pista 1", ""), file(2, "Pista 1", ""), file(3, "Luna", "Ana")),
            listOf(online("a", "Luna (En vivo)", "Ana"), online("b", "Pista 1", "")),
        )
        assertEquals(5, all.size)
    }

    @Test
    fun excludedFoldersLeaveTheWholeLibrary() {
        val content = LibraryContent.of(listOf(file(1, "Luna", "Ana", "Cielo"), file(2, "Nota", "Yo", "Voz", "WhatsApp")), listOf(online("a", "Sol", "Bea")), setOf("WhatsApp"))
        assertEquals(listOf("Luna", "Sol"), content.all.map { it.title })
        assertEquals(listOf("Cielo"), content.albums.map { it.title })
        assertEquals(listOf("Ana", "Bea"), content.artists.map { it.title })
        assertTrue(content.ready)
    }

    @Test
    fun artistsInOtherAlphabetsAreNotMixed() =
        assertEquals(2, listOf(file(1, "a", "米津玄師"), file(2, "b", "宇多田ヒカル")).groupByArtist().size)

    @Test
    fun searchCoversEveryKind() {
        val content = LibraryContent.of(listOf(file(1, "Canción", "María", "Otoño")), emptyList(), emptySet())
        val lists = listOf(
            Playlist(1, "favorites", 3, isFavorites = true), Playlist(2, "Noches de otoño", 4),
            Playlist(3, "Otoño Deluxe", 9, source = "MPREb_1", artist = "María"),
        )
        val hits = content.search("otono", lists)
        assertEquals(listOf(2L), hits.playlists.map { it.id })
        assertEquals(listOf(3L), hits.savedAlbums.map { it.id })
        assertEquals(listOf("Otoño"), hits.albums.map { it.title })
        assertEquals(listOf("Canción"), hits.songs.map { it.title })
        assertEquals(listOf("María"), content.search("maria", lists).artists.map { it.title })
        assertEquals(LibraryHits(), content.search("  ", lists))
    }

    @Test
    fun aSearchInAnotherAlphabetDoesNotReturnEverything() {
        val songs = listOf(file(1, "夜に駆ける", "YOASOBI"), file(2, "Luna", "Ana"))
        assertEquals(listOf("local:1"), songs.filterQuery("夜").map { it.id })
    }
}
