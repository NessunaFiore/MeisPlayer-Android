package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.link.LastPlayback
import com.nessunafiore.meisplayer.link.LinkState
import com.nessunafiore.meisplayer.link.LinkTrack
import com.nessunafiore.meisplayer.link.Outlet
import com.nessunafiore.meisplayer.link.Place
import com.nessunafiore.meisplayer.link.Playback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceTest {
    private val song = LinkTrack("Tema", listOf("Alguien"), null, 200_000, null, "abcdefghijk")
    private val on = Playback(song, playing = true)
    private val off = Playback(song)

    @Test fun whoStartsLastKeepsTheMusic() {
        val (pc, none) = Place().next(false, on, 10_000)
        assertTrue(pc.away); assertNull(none)
        // Empieza aquí mientras suena allí.
        val (here, quiet) = pc.next(true, on, 11_000)
        assertEquals(Place.Quiet.THERE, quiet); assertFalse(here.away)
        // Un aviso atrasado de la PC no calla al teléfono.
        val (late, _) = here.next(true, off, 11_100)
        assertEquals(Place.Quiet.THERE, late.next(true, on, 11_300).second)
        // Más tarde empieza allí.
        val (calm, _) = late.next(true, off, 20_000)
        val (back, hush) = calm.next(true, on, 21_000)
        assertEquals(Place.Quiet.HERE, hush)
        assertTrue(back.next(false, on, 21_100).first.away)
    }

    @Test fun theComputerWinsWhenBothWerePlaying() = assertEquals(Place.Quiet.HERE, Place(here = true).next(true, on, 5_000).second)

    @Test fun aPausedComputerIsRememberedForAWhile() {
        val (pc, _) = Place().next(false, on, 0)
        val (paused, _) = pc.next(false, off, 60_000)
        assertTrue(paused.away)
        assertFalse(paused.next(false, off, 60_000 + Place.REMEMBER_MS).first.away)
        assertFalse(paused.next(false, null, 61_000).first.away)
        assertFalse(Place().next(false, off, 1_000).first.away)
    }

    @Test fun reopeningShowsWhatTheComputerWasPlaying() {
        val at = 1_000_000L
        val back = LastPlayback.held(on.copy(positionMs = 10_000, durationMs = 200_000), at, at + 5_000)
        assertTrue(back.holding && Outlet.shown(back).isPlaying)
        assertEquals(15_000, Outlet.position(back, at + 5_000))
        // Terminó mientras tanto: se espera a saber cuál suena.
        val later = LastPlayback.held(on.copy(durationMs = 200_000), at, at + 300_000)
        assertTrue(later.holding && later.playback.loading && !later.playback.playing)
        // En pausa se sigue viendo la PC, también al llegar su estado.
        val paused = LastPlayback.held(off, at, at + 60_000)
        assertTrue(Place(away = paused.holding, heard = paused.at).next(false, paused.playback, at + 60_000).first.away)
        assertFalse(LastPlayback.held(off, at, at + Place.REMEMBER_MS).holding)
        assertFalse(LastPlayback.held(on, at, at + 3_600_000).holding)
        assertFalse(LastPlayback.held(Playback(), at, at).holding)
    }

    @Test fun showsTheSongAndItsTime() {
        val pc = LinkState("PC", true, on.copy(positionMs = 1_000, durationMs = 200_000), listOf(song.copy(videoId = null)), at = 5_000)
        assertEquals(4_000, Outlet.position(pc, 8_000))
        assertEquals(200_000, Outlet.position(pc, 900_000))
        val ui = Outlet.shown(pc)
        assertEquals("ytmusic:abcdefghijk", ui.current?.id)
        assertEquals(listOf(1), ui.next)
        assertTrue(ui.queue[1].id.startsWith(LinkTrack.AWAY))
    }
}
