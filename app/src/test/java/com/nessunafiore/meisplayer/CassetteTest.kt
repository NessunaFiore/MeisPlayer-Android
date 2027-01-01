package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.data.settings.Settings
import com.nessunafiore.meisplayer.data.settings.Skin
import com.nessunafiore.meisplayer.feature.cassette.LabelCrop
import com.nessunafiore.meisplayer.feature.cassette.TapeShape
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.startOf
import com.nessunafiore.meisplayer.skin.LocalMusic
import com.nessunafiore.meisplayer.skin.OfflineGate
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class CassetteTest {
    @Test fun onlyLyricsLeaveTheThemeOffline() {
        assertTrue(OfflineGate.allows("lrclib.net"))
        for (host in listOf("music.youtube.com", "api.github.com", "lrclib.net.example.com", "notlrclib.net")) assertFalse(host, OfflineGate.allows(host))
        val http = OkHttpClient.Builder().addInterceptor(OfflineGate { true }).build()
        val error = runCatching { http.newCall(Request.Builder().url("https://music.youtube.com/").build()).execute() }.exceptionOrNull()
        assertTrue("$error", error is IOException && error.message == "sin internet en este tema")
    }

    @Test fun theSkinIsReadBackAndUnknownOnesAreNormal() {
        for (skin in Skin.entries) assertEquals(skin, Skin.fromKey(skin.key))
        assertEquals(Skin.NONE, Skin.fromKey("vinyl"))
        assertEquals(Skin.NONE, Skin.fromKey(null))
        assertFalse(Settings().offline)
        assertTrue(Settings(skin = Skin.CASSETTE).offline)
    }

    @Test fun onlySongsOnThePhoneArePlayed() = runBlocking {
        val file = Track("local:1", "A", "x", uri = "content://1", coverUrl = "content://cover/1")
        val saved = Track("ytmusic:b", "B", "x", videoId = "b", coverUrl = "https://i.ytimg.com/b.jpg")
        val online = Track("ytmusic:c", "C", "x", videoId = "c")
        val lost = Track("d", "D", "x")
        val kept = LocalMusic({ listOf(file) }, { if (it == "b") "content://1" else null }, { true }).of(listOf(online, file, saved, lost))
        assertEquals(listOf("local:1", "ytmusic:b"), kept.map { it.id })
        // Suena de su archivo y con la portada del teléfono.
        assertEquals("content://1", kept[1].uri)
        assertEquals("content://cover/1", kept[1].coverUrl)
    }

    @Test fun aSavedSongKeepsItsCoverIfThePhoneHasNone() = runBlocking {
        val file = Track("local:1", "A", "x", uri = "content://1", coverUrl = "content://cover/1")
        val saved = Track("ytmusic:b", "B", "x", videoId = "b", coverUrl = "https://i.ytimg.com/b.jpg")
        val unread = LocalMusic({ emptyList() }, { "content://1" }, { true })
        val noImage = LocalMusic({ listOf(file) }, { "content://1" }, { false })
        for (music in listOf(unread, noImage)) assertEquals(saved.coverUrl, music.of(listOf(saved)).single().coverUrl)
    }

    @Test fun playingNothingIsNotAnError() {
        assertEquals(null, startOf(0, 0, false))
        assertEquals(null, startOf(0, 0, true))
        assertEquals(2, startOf(3, 9, false))
        assertEquals(0, startOf(3, -1, false))
        assertTrue(startOf(3, 0, true) in 0..2)
    }

    @Test fun theQueueKeepsItsPlace() {
        val ids = listOf("a", "b", "c", "d")
        assertEquals(1 to true, LocalMusic.place(ids, 2, setOf("a", "c")))
        // La que sonaba no está en el teléfono: toca la siguiente.
        assertEquals(1 to false, LocalMusic.place(ids, 2, setOf("a", "d")))
        assertEquals(0 to false, LocalMusic.place(ids, 0, setOf("d")))
    }

    @Test fun tapeGoesFromOneReelToTheOther() {
        assertEquals(212f, TapeShape.radius(1f), 0.01f)
        assertEquals(105f, TapeShape.radius(0f), 0.01f)
        fun area(r: Float) = r * r
        // La cinta que pierde uno la gana el otro.
        for (p in listOf(0f, 0.3f, 0.5f, 1f)) assertEquals(area(105f) + area(212f), area(TapeShape.radius(p)) + area(TapeShape.radius(1 - p)), 2f)
    }

    @Test fun theLabelShowsThePartWithDetail() {
        assertEquals(20, LabelCrop.best(IntArray(100).also { for (y in 20..60) it[y] = 1_000 }, 41))
        assertEquals(0, LabelCrop.best(IntArray(100) { 1 }, 100))
        // Sin nada que destacar, cerca de arriba.
        assertEquals(12, LabelCrop.best(IntArray(100) { 10 }, 41))
        val side = LabelCrop.SIDE
        val rows = LabelCrop.detail(IntArray(side * side) { if (it / side >= 50) -1 else -0x1000000 })
        assertTrue(rows[50] > 0)
        assertEquals(0, rows[20])
    }
}
