package com.nessunafiore.meisplayer

import androidx.compose.ui.geometry.Offset
import com.nessunafiore.meisplayer.feature.mp3.Mp3Color
import com.nessunafiore.meisplayer.feature.mp3.Mp3Nav
import com.nessunafiore.meisplayer.feature.mp3.NowMode
import com.nessunafiore.meisplayer.feature.mp3.Page
import com.nessunafiore.meisplayer.feature.mp3.Side
import com.nessunafiore.meisplayer.feature.mp3.WheelTurn
import com.nessunafiore.meisplayer.feature.mp3.initialOf
import com.nessunafiore.meisplayer.feature.mp3.scrollTop
import com.nessunafiore.meisplayer.feature.mp3.sideOf
import com.nessunafiore.meisplayer.news.hasNews
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Mp3Test {
    @Test fun menuGoesBackToTheRowItCameFrom() {
        val nav = Mp3Nav()
        assertTrue(nav.move(1, 8))
        nav.open(Page.Letters)
        nav.move(4, 20)
        nav.open(Page.Letter("E"))
        assertTrue(nav.back())
        assertEquals(4, nav.here.at)
        assertTrue(nav.back())
        assertEquals(Page.Home to 1, nav.here.page to nav.here.at)
        assertFalse(nav.back())
    }

    @Test fun nowPlayingIsNeverOpenTwiceAndLeavesItsModeFirst() {
        val nav = Mp3Nav()
        nav.openNow(NowMode.LYRICS)
        nav.back()
        assertEquals(Page.Now to NowMode.INFO, nav.here.page to nav.mode)
        nav.open(Page.Queue)
        nav.openNow()
        nav.back()
        assertEquals(Page.Queue, nav.here.page)
        nav.back()
        assertEquals(Page.Home, nav.here.page)
    }

    @Test fun rowsStopAtBothEnds() {
        val nav = Mp3Nav()
        assertFalse(nav.move(-1, 5))
        assertTrue(nav.move(12, 5))
        assertEquals(4, nav.here.at)
        assertFalse(nav.move(1, 5))
        assertFalse(Mp3Nav().move(1, 0))
    }

    @Test fun theListOnlyScrollsWhenTheRowLeavesTheScreen() {
        assertEquals(0, scrollTop(0, 7, 8, 20))
        assertEquals(1, scrollTop(0, 8, 8, 20))
        assertEquals(5, scrollTop(6, 5, 8, 20))
        assertEquals(12, scrollTop(40, 19, 8, 20))
        assertEquals(0, scrollTop(-3, 0, 8, 4))
    }

    @Test fun theWheelCountsStepsAcrossTheHalfTurn() {
        val wheel = WheelTurn()
        assertEquals(0, wheel.turn(170f, 178f))
        assertEquals(1, wheel.turn(178f, -172f))
        assertEquals(-2, wheel.turn(-172f, 152f))
    }

    @Test fun eachSideOfTheWheelIsItsOwnButton() {
        assertEquals(Side.CENTER, sideOf(Offset(0.1f, -0.2f)))
        assertEquals(Side.MENU, sideOf(Offset(0.1f, -0.8f)))
        assertEquals(Side.PLAY, sideOf(Offset(0f, 0.8f)))
        assertEquals(Side.NEXT, sideOf(Offset(0.8f, 0.2f)))
        assertEquals(Side.PREVIOUS, sideOf(Offset(-0.8f, 0.2f)))
    }

    @Test fun songsAreFoundByTheirFirstLetter() {
        assertEquals(listOf("A", "E", "#", "#", "#"), listOf("Ángel", "¿Es tarde?", "24 horas", "...", "").map(::initialOf))
    }

    @Test fun theColorIsReadBack() {
        for (c in Mp3Color.entries) assertEquals(c, Mp3Color.fromKey(c.key))
        assertEquals(Mp3Color.SILVER, Mp3Color.fromKey("green"))
    }

    @Test fun newsAreToldOnceAndOnlyAfterAnUpdate() {
        assertTrue(hasNews(null, updated = true))
        assertTrue(hasNews("2.9", updated = true))
        assertFalse(hasNews("3.0", updated = true))
        assertFalse(hasNews(null, updated = false))
    }
}
