package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.spotify.SpotifyApi
import com.nessunafiore.meisplayer.spotify.SpotifyProblem
import com.nessunafiore.meisplayer.spotify.SpotifyPublic
import com.nessunafiore.meisplayer.spotify.spotifyHttpError
import com.nessunafiore.meisplayer.spotify.spotifyProblem
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.UnknownHostException

class SpotifyProblemTest {
    @Test
    fun eachFailureHasItsReason() {
        assertEquals(SpotifyProblem.PERMISSION, spotifyHttpError(403).problem)
        assertEquals(SpotifyProblem.WAIT, spotifyHttpError(429).problem)
        assertEquals(SpotifyProblem.NETWORK, UnknownHostException().spotifyProblem())
        val missing = runCatching { SpotifyPublic.page("<html></html>", "playlist") }.exceptionOrNull()
        assertEquals(SpotifyProblem.PRIVATE, missing?.spotifyProblem())
    }

    @Test
    fun onlyPlaylistsBecomeAList() {
        assertEquals("spotify:37i9dQZF1DXcBWIGoYBM5M", SpotifyPublic.listOf("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=x"))
        assertNull(SpotifyPublic.listOf("https://open.spotify.com/album/37i9dQZF1DXcBWIGoYBM5M"))
    }

    @Test
    fun bothModesSearchTheSameSong() {
        val page = """<script id="__NEXT_DATA__" type="application/json">{"props":{"pageProps":{"state":{"data":{"entity":{"name":"L",
            "trackList":[{"title":"Uno","subtitle":"Ana, Beto","duration":1000}]}}}}}}</script>"""
        val row = JSONObject("""{"track":{"name":"Uno","duration_ms":1000,"artists":[{"name":"Ana"},{"name":"Beto"}]}}""")
        assertEquals(SpotifyPublic.page(page, "playlist").tracks.single(), SpotifyApi.track(row))
    }
}
