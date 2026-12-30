package com.nessunafiore.meisplayer.wrapped

import com.nessunafiore.meisplayer.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class WrappedRepositoryTest {
    private fun fakeRow(i: Int, artist: String, plays: Int): WrappedDao.Row {
        val track = Track(
            id = "yt:v$i",
            title = "Song $i",
            artist = artist,
            album = "Album $i",
            durationMs = 180_000L,
            coverUrl = null,
            videoId = "v$i",
        )
        return WrappedDao.Row(track, artist, plays, plays * 180_000L)
    }

    @Test
    fun targetYearMatchesDec1ToJan15Window() {
        val dec = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 1) }
        val jan10 = Calendar.getInstance().apply { set(2027, Calendar.JANUARY, 10) }
        val jan20 = Calendar.getInstance().apply { set(2027, Calendar.JANUARY, 20) }
        val jul = Calendar.getInstance().apply { set(2026, Calendar.JULY, 15) }
        assertEquals(2026, WrappedRepository.targetYear(dec))
        assertEquals(2026, WrappedRepository.targetYear(jan10))
        assertNull(WrappedRepository.targetYear(jan20))
        assertNull(WrappedRepository.targetYear(jul))
    }

    @Test
    fun returnsNullBelowMinimumThresholdForNewUsers() {
        val few = (1..5).map { fakeRow(it, "Artist $it", 2) }
        assertNull(WrappedRepository.buildSummary(2026, few))
    }

    @Test
    fun buildsSummaryAndCleansYouTubeTopicSuffixes() {
        val rows = buildList {
            add(fakeRow(1, "Hot Freaks - Topic", 10))
            add(fakeRow(2, "Hot Freaks - Tema", 8))
            add(fakeRow(3, "Enjambre", 7))
            add(fakeRow(4, "VAZCO", 5))
            for (i in 5..16) add(fakeRow(i, "Artist $i", 1))
        }
        val summary = WrappedRepository.buildSummary(2026, rows)
        assertNotNull(summary)
        requireNotNull(summary)
        assertEquals(2026, summary.year)
        assertEquals(42, summary.totalPlays)
        assertEquals(16, summary.distinctSongs)
        assertEquals("Hot Freaks", summary.topArtists.first().name)
        assertEquals(18, summary.topArtists.first().plays)
        assertEquals("Hot Freaks", summary.artistTrivia?.correctId)
        assertEquals("yt:v1", summary.songTrivia?.correctId)
    }
}
