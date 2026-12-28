package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.feature.player.lineUp
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.PlayerUi
import com.nessunafiore.meisplayer.player.Suggested
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionsTest {
    private fun track(id: String) = Track(id, id, "")
    private fun tracks(vararg ids: String) = ids.map(::track)

    @Test fun `propone solo lo que no está en la cola`() {
        val found = Suggested.pick(tracks("a", "b", "c", "c"), setOf("a", "z"), "z")
        assertEquals(listOf("b", "c"), found.tracks.map { it.id })
        assertEquals(false, found.again)
    }

    @Test fun `si ya sonaron todas, repite salvo la última`() {
        val found = Suggested.pick(tracks("a", "z"), setOf("a", "z"), "z")
        assertEquals(listOf("a"), found.tracks.map { it.id })
        assertTrue(found.again)
    }

    @Test fun `la cola conserva lo escuchado y deja aparte lo que espera`() {
        val queue = tracks("a", "b", "x", "y")
        val ui = PlayerUi(current = queue[1], queue = queue, index = 1, next = listOf(2, 3), played = listOf(0))
        val proposed = Suggested("b", tracks("x", "y"), waiting = true)
        assertEquals(listOf(0, 1), lineUp(ui, proposed))
        assertEquals(listOf(0, 1, 2, 3), lineUp(ui, Suggested()))
    }

    @Test fun `una propuesta añadida a mano sí está en la cola`() {
        val queue = tracks("a", "x", "x")
        val ui = PlayerUi(current = queue[0], queue = queue, index = 0, next = listOf(1, 2))
        assertEquals(listOf(0, 1), lineUp(ui, Suggested("a", tracks("x"), waiting = true)))
    }
}
