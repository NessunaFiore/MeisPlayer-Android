package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.core.ui.SoftBlur
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftBlurTest {
    @Test
    fun aPlainImageStaysTheSame() {
        val plain = IntArray(12 * 8) { 0xFF336699.toInt() }
        assertArrayEquals(plain, SoftBlur.blur(plain, 12, 8, 3))
    }

    @Test
    fun aHardEdgeBecomesGradual() {
        val edge = IntArray(20 * 4) { if (it % 20 < 10) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        val row = SoftBlur.blur(edge, 20, 4, 3).take(20).map { it and 0xFF }
        assertTrue(row.zipWithNext().all { (a, b) -> b in a..a + 60 })
        assertTrue(row.first() < 10 && row.last() > 245)
    }
}
