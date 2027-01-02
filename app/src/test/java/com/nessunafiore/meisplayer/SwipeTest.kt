package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.core.ui.swipeWay
import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeTest {
    private fun way(moved: Float, velocity: Float = 0f) = swipeWay(moved, velocity, distance = 100f, fling = 500f)

    @Test
    fun aLongDragCounts() {
        assertEquals(-1, way(-120f))
        assertEquals(1, way(120f))
        assertEquals(0, way(60f))
    }

    @Test
    fun aShortFlickCounts() {
        assertEquals(-1, way(-20f, -900f))
        assertEquals(1, way(20f, 900f))
    }

    /** Arrepentirse y soltar devolviéndose no hace nada. */
    @Test
    fun flickingBackCancels() {
        assertEquals(0, way(150f, -900f))
        assertEquals(0, way(-150f, 900f))
    }
}
