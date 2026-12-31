package com.nessunafiore.meisplayer.data.library

import com.nessunafiore.meisplayer.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySortTest {
    private fun song(id: String, artist: String, album: String) =
        Track(id = id, title = "Song $id", artist = artist, album = album)

    @Test
    fun cleansYoutubeTopicSuffixes() {
        assertEquals("Karen y Los Remedios", cleanArtist("Karen y Los Remedios - Tema"))
        assertEquals("Ramona", cleanArtist("Ramona - Topic"))
        assertEquals("Artist", cleanArtist("Artist - Argomento"))
    }

    @Test
    fun unifiesAlbumsWithCollaboratorsAndTopicSuffix() {
        val tracks = listOf(
            song("1", "Ramona", "Los Himnos del Amor"),
            song("2", "Ramona, David Velasco", "Los Himnos del Amor"),
            song("3", "Ramona - Tema", "Los Himnos del Amor"),
        )
        val albums = tracks.groupByAlbum()
        assertEquals(1, albums.size)
        assertEquals("Ramona", albums[0].subtitle)
        assertEquals(3, albums[0].tracks.size)
    }

    @Test
    fun unifiesArtistsWithoutTopicSuffixOrCollaborators() {
        val tracks = listOf(
            song("1", "Ramona", "Los Himnos del Amor"),
            song("2", "Ramona, David Velasco", "Los Himnos del Amor"),
            song("3", "Ramona - Tema", "Portales"),
        )
        val artists = tracks.groupByArtist()
        assertEquals(1, artists.size)
        assertEquals("Ramona", artists[0].title)
        assertEquals(3, artists[0].tracks.size)
    }
}
