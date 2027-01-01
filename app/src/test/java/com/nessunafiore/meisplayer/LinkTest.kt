package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.link.Action
import com.nessunafiore.meisplayer.link.LinkCrypto
import com.nessunafiore.meisplayer.link.LinkQr
import com.nessunafiore.meisplayer.link.LinkRepository
import com.nessunafiore.meisplayer.link.LinkTrack
import com.nessunafiore.meisplayer.link.Message
import com.nessunafiore.meisplayer.link.Playback
import com.nessunafiore.meisplayer.taste.YouTubeHistory
import com.nessunafiore.meisplayer.update.Release
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkTest {
    /** Mismos valores que el test del escritorio: si uno cambia, dejan de entenderse. */
    @Test fun matchesTheComputer() {
        val key = LinkCrypto.fromCode("ABCD2345", "0123456789abcdef".toByteArray())
        assertEquals("lPDrnj+nfHDFxuaVF2xKxSr7W7FSj6LCC4CbDapWtOU=", LinkCrypto.encode(key))
        assertEquals("\"mei\"", LinkCrypto.open(key, LinkCrypto.PC, "YWJjZGVmZ2hpamtse1R3I5hqq+Tt17urjUFkEgGY33WT"))
        assertEquals("04c16bf305dd9866f64648eee7fd62dc", LinkCrypto.pairChannelId("ABCD2345"))
        val sealed = LinkCrypto.seal(key, LinkCrypto.PHONE, "hola")
        assertEquals("hola", LinkCrypto.open(key, LinkCrypto.PHONE, sealed))
        // Un mensaje propio no se puede devolver como si viniera del otro.
        assertTrue(runCatching { LinkCrypto.open(key, LinkCrypto.PC, sealed) }.isFailure)
    }

    @Test fun messagesSurviveTheTrip() {
        val t = LinkTrack("A", listOf("B"), null, 1000, null, "dQw4w9WgXcQ")
        for (m in listOf(
            Message.State(Playback(t, true, false, 5, 1000, 0.5f)), Message.Upcoming(listOf(t)), Message.Command(Action.SEEK, 1200.0),
            Message.Transfer(listOf(t), 5, true), Message.Pull, Message.Refused, Message.Ping,
        )) assertEquals(m, Message.fromJson(JSONObject(m.toJson().toString())))
        assertNull(Message.fromJson(JSONObject("{\"type\":\"futuro\"}")))
    }

    @Test fun readsOnlyItsOwnQr() {
        assertEquals(LinkQr("192.168.1.20:47813", "K7QM3XRP"), LinkQr.parse("MEIS:192.168.1.20:47813:K7QM3XRP"))
        assertNull(LinkQr.parse("https://example.com"))
        assertNull(LinkQr.parse("MEIS:192.168.1.20:47813:K7QM3XRP/x"))
    }

    @Test fun onlyTellsWhatChanged() {
        val a = Playback(null, true, false, 1000, 9000, 1f)
        assertFalse(LinkRepository.changed(a, a.copy(positionMs = 2000), 1000))
        assertTrue(LinkRepository.changed(a, a.copy(positionMs = 7000), 1000))
        assertTrue(LinkRepository.changed(a, a.copy(playing = false), 0))
        val quiet = a.copy(playing = false, idleMs = 0)
        assertFalse(LinkRepository.changed(quiet, quiet.copy(idleMs = 60_000), 60_000))
        assertTrue(LinkRepository.changed(quiet, quiet.copy(idleMs = 100), 60_000))
    }

    @Test fun picksOnlyNewerReleasesFromTheProject() {
        fun release(tag: String, url: String) = JSONObject("{\"tag_name\":\"$tag\",\"assets\":[{\"name\":\"M.apk\",\"size\":5,\"browser_download_url\":\"$url\"}]}")
        val own = "https://github.com/NessunaFiore/MeisPlayer-Android/releases/download/V2.5/M.apk"
        assertEquals("2.5", Release.pick(release("V2.5", own), "2.4.0")?.version)
        assertNull(Release.pick(release("V2.4.0", own), "2.4.0"))
        assertNull(Release.pick(release("V2.0", own), "2.4.0"))
        assertNull(Release.pick(release("V2.5", "https://example.com/M.apk"), "2.4.0"))
    }

    @Test fun theNoticeOnlyGoesToYouTube() {
        fun player(url: String) = JSONObject("{\"playbackTracking\":{\"videostatsPlaybackUrl\":{\"baseUrl\":\"$url\"}}}")
        assertNotNull(YouTubeHistory.address(player("https://s.youtube.com/api/stats/playback?docid=a")))
        assertNull(YouTubeHistory.address(player("https://youtube.com.example.org/x")))
        assertNull(YouTubeHistory.address(player("http://s.youtube.com/x")))
        assertNull(YouTubeHistory.address(JSONObject()))
    }
}
