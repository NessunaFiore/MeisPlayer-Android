package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.download.StorageAccess
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.wrapped.RankedArtist
import com.nessunafiore.meisplayer.wrapped.RankedSong
import com.nessunafiore.meisplayer.wrapped.WrappedCovers
import com.nessunafiore.meisplayer.wrapped.WrappedDao
import com.nessunafiore.meisplayer.wrapped.WrappedSummary
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class WrappedCoversTest {
    private val file = Track("pc:as the world caves in|matt maltese", "As the World Caves In", "Matt Maltese", durationMs = 219_000)
    private val fine = Track("pc:bbbbbbbbbbb", "B", "VAZCO", videoId = "bbbbbbbbbbb", coverUrl = "https://x/b")
    private val found = Track.stream("ogJ7SSYq-i8", "As the World Caves In", "Matt Maltese", "Bad Contestant", 219_000, "https://x/a")
    private val summary = WrappedSummary(
        year = 2026, quarter = 0, totalMinutes = 1, totalPlays = 2, distinctArtists = 2, distinctSongs = 2,
        topArtists = listOf(RankedArtist("Matt Maltese", 1, file), RankedArtist("VAZCO", 1, fine)),
        topSongs = listOf(RankedSong(file, 1), RankedSong(fine, 1)), topPlaylistTracks = listOf(file, fine), artistTrivia = null, songTrivia = null,
    )

    @Test fun onlyTheOnesWithoutPictureAreSearchedOnce() = runBlocking {
        val saved = mutableListOf<Track>()
        var asked = 0
        val covers = WrappedCovers(saved::add) { asked += it.size; it.map { Result.success(found) } }
        assertEquals(1, covers.fill(summary))
        assertEquals(1, asked)
        assertEquals(file.id, saved.single().id)
        assertEquals("https://x/a", saved.single().coverUrl)
        assertEquals("ogJ7SSYq-i8", saved.single().videoId)
    }

    @Test fun whatDoesNotExistIsNotSearchedAgainButAFailureIs() = runBlocking {
        var asked = 0
        val none = WrappedCovers({ }) { asked++; it.map { Result.success(null) } }
        repeat(2) { assertEquals(0, none.fill(summary)) }
        assertEquals(1, asked)
        val offline = WrappedCovers({ }) { asked++; it.map { Result.failure(IOException()) } }
        repeat(2) { assertEquals(0, offline.fill(summary)) }
        assertEquals(3, asked)
    }

    @Test fun aNewSummaryFromThePcKeepsThePicture() {
        val known = file.copy(coverUrl = "https://x/a", videoId = "ogJ7SSYq-i8")
        assertEquals("https://x/a", WrappedDao.keep(file, known).coverUrl)
        assertEquals(file, WrappedDao.keep(file, null))
        assertEquals(fine, WrappedDao.keep(fine, known))
    }

    @Test fun onlyOldPhonesAskForStorage() {
        assertTrue(StorageAccess.needed(28))
        assertFalse(StorageAccess.needed(29))
    }
}
