package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.link.LostTracks
import com.nessunafiore.meisplayer.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LostTracksTest {
    @Test fun aComputerFileBecomesPlayableAndKeepsItsKey() {
        val lost = Track("pc:as the world caves in|matt maltese", "As the World Caves In", "Matt Maltese", durationMs = 218_754)
        assertTrue(lost.isLost)
        val done = LostTracks.complete(lost, Track.stream("ogJ7SSYq-i8", "As the World Caves In", "Matt Maltese", "Bad Contestant", 219_000, "https://x/y"))
        assertFalse(done.isLost)
        assertEquals(lost.copy(videoId = "ogJ7SSYq-i8", coverUrl = "https://x/y"), done)
        assertTrue(done.isStream)
    }
}
