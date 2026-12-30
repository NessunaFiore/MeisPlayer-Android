package com.nessunafiore.meisplayer.wrapped

import com.nessunafiore.meisplayer.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class WrappedRepositoryTest {
    private fun date(year: Int, month: Int, day: Int): Calendar = Calendar.getInstance().apply {
        set(year, month, day, 12, 0, 0)
    }

    @Test
    fun targetPeriodRespectsSeasonalAndAnnualWindows() {
        assertEquals(WrappedPeriod(2026, 0), WrappedRepository.targetPeriod(date(2026, Calendar.DECEMBER, 1)))
        assertEquals(WrappedPeriod(2026, 0), WrappedRepository.targetPeriod(date(2027, Calendar.JANUARY, 15)))
        assertNull(WrappedRepository.targetPeriod(date(2027, Calendar.JANUARY, 16)))

        assertEquals(WrappedPeriod(2026, 1), WrappedRepository.targetPeriod(date(2026, Calendar.APRIL, 5)))
        assertNull(WrappedRepository.targetPeriod(date(2026, Calendar.APRIL, 20)))

        assertEquals(WrappedPeriod(2026, 2), WrappedRepository.targetPeriod(date(2026, Calendar.JULY, 10)))
        assertEquals(WrappedPeriod(2026, 3), WrappedRepository.targetPeriod(date(2026, Calendar.OCTOBER, 1)))
        assertNull(WrappedRepository.targetPeriod(date(2026, Calendar.NOVEMBER, 15)))
    }

    @Test
    fun buildsQuarterlySummaryWithLowerThresholdsAndNoTrivia() {
        val rows = (1..8).map { i ->
            val track = Track(id = "t$i", title = "Song $i", artist = "Artist ${i % 4}", durationMs = 180_000L)
            WrappedDao.Row(track, track.artist, plays = 2, durationMs = 360_000L)
        }
        val summary = WrappedRepository.buildSummary(2026, rows, quarter = 1)
        assertNotNull(summary)
        assertEquals(1, summary!!.quarter)
        assertEquals(16, summary.totalPlays)
        assertNull(summary.artistTrivia)
        assertNull(summary.songTrivia)
    }

    @Test
    fun buildsAnnualSummaryWithBothTrivias() {
        val rows = (1..15).map { i ->
            val track = Track(id = "t$i", title = "Song $i", artist = "Artist ${i % 5}", durationMs = 180_000L)
            WrappedDao.Row(track, track.artist, plays = 2 + (i % 3), durationMs = 360_000L)
        }
        val summary = WrappedRepository.buildSummary(2026, rows, quarter = 0)
        assertNotNull(summary)
        assertEquals(0, summary!!.quarter)
        assertNotNull(summary.artistTrivia)
        assertNotNull(summary.songTrivia)
    }
}
