package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.link.Held
import com.nessunafiore.meisplayer.link.LinkRepository
import com.nessunafiore.meisplayer.link.Action
import com.nessunafiore.meisplayer.link.LastPlayback
import com.nessunafiore.meisplayer.link.LinkState
import com.nessunafiore.meisplayer.link.LinkTrack
import com.nessunafiore.meisplayer.link.Message
import com.nessunafiore.meisplayer.link.Outlet
import com.nessunafiore.meisplayer.link.Place
import com.nessunafiore.meisplayer.link.Playback
import com.nessunafiore.meisplayer.link.Wanted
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

    @Test fun inSilenceTheMusicStaysWhereItLastPlayed() {
        // Se pausó en la PC: aquí se ve lo suyo, por mucho que pase.
        assertTrue(Place(away = true).next(false, off, 90_000_000, sounded = 60_000, mine = 1_000).first.away)
        // Se pausó aquí y se vuelve a pulsar aquí: no se mueve.
        assertFalse(Place(here = true).next(false, off, 70_000, sounded = 60_000, mine = 70_000).first.away)
        assertFalse(Place(away = true).next(false, null, 61_000, sounded = 60_000).first.away)
        assertFalse(Place().next(false, off, 1_000).first.away)
    }

    @Test fun knowsWhenTheComputerLastPlayed() {
        assertEquals(5_000, LinkState().hear(on, 5_000).sounded)
        assertEquals(2_000, LinkState().hear(off.copy(idleMs = 3_000), 5_000).sounded)
        // Una versión anterior no lo dice: cuenta cuándo se la oyó callar.
        assertEquals(6_000, LinkState().hear(on, 5_000).hear(off, 6_000).sounded)
        assertEquals(6_000, LinkState().hear(on, 5_000).hear(off, 6_000).hear(off, 9_000).sounded)
    }

    @Test fun continuesHereFromTheRightPlace() {
        val queue = Message.Transfer(listOf("a", "b", "c").map { song.copy(title = it) }, 500, false)
        fun from(action: Action, value: Double? = null) = Wanted.by(action, value)!!.of(queue).let { Triple(it.tracks[0].title, it.positionMs, it.playing) }
        assertEquals(Triple("a", 500L, true), from(Action.PLAY))
        assertEquals(Triple("b", 0L, true), from(Action.JUMP, 0.0))
        assertEquals(Triple("c", 0L, true), from(Action.JUMP, 1.0))
        assertEquals(Triple("c", 0L, true), from(Action.JUMP, 90.0))
        listOf(Action.PAUSE, Action.NEXT, Action.PREVIOUS).forEach { assertNull(Wanted.by(it, null)) }
        assertFalse(Wanted(at = 0).waiting(20_000))
    }

    @Test fun skippingWhilePausedStaysPaused() {
        val paused = LinkState(playback = off.copy(track = song, positionMs = 900), upcoming = listOf(song.copy(title = "b")))
        val next = paused.passed(forward = true)
        assertEquals("b", next.playback.track?.title)
        assertEquals(0L, next.playback.positionMs)
        assertTrue(!next.playback.sounds && next.upcoming.isEmpty())
        // Al final de la cola no cambia nada.
        assertEquals(next, next.passed(forward = true))
        assertEquals(0L, paused.passed(forward = false).playback.positionMs)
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
        assertTrue(Place(away = paused.holding).next(false, paused.playback, at + 60_000, paused.sounded).first.away)
        assertFalse(LastPlayback.held(off, at, at + LastPlayback.PAUSED_MS).holding)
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

    @Test fun anAnswerThatComesTooLateDoesNotStopTheMusicHere() {
        assertTrue(LinkRepository.tooLate(playing = false, since = 3_000))
        assertFalse(LinkRepository.tooLate(playing = true, since = 3_000))
        assertFalse(LinkRepository.tooLate(playing = false, since = 60_000))
    }

    @Test fun whatWasPausedFromHereGoesOnThere() {
        val held = Held(1_000)
        assertFalse(Held().holds(1_000))
        assertTrue(held.holds(1_000 + Held.HELD_MS / 2))
        assertFalse(held.holds(1_000 + Held.HELD_MS))
        assertTrue(held.after(here = false, there = true, now = 2_000).holds(2_000))
        assertFalse(held.after(here = false, there = true, now = 9_000).holds(9_000))
        assertFalse(held.after(here = true, there = false, now = 2_000).holds(2_000))
    }
}
