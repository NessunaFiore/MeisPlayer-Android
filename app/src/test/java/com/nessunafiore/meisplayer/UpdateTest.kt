package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.update.Release
import com.nessunafiore.meisplayer.update.Updater
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {
    private val hour = 60 * 60 * 1000L

    @Test
    fun looksForUpdatesOnceADay() {
        val now = 1_000 * hour
        assertTrue(Updater.isDue(0, now))
        assertFalse(Updater.isDue(now - 23 * hour, now))
        assertTrue(Updater.isDue(now - 24 * hour, now))
        assertTrue("reloj atrasado", Updater.isDue(now + hour, now))
    }

    @Test
    fun onlyNewerReleasesAreOffered() {
        val url = "https://github.com/NessunaFiore/MeisPlayer-Android/releases/download/V2.4.10/MeisPlayer.apk"
        val release = JSONObject("""{"tag_name":"V2.4.10","assets":[{"name":"MeisPlayer.apk","browser_download_url":"$url","size":5}]}""")
        assertEquals("2.4.10", Release.pick(release, "2.4.4")?.version)
        assertNull(Release.pick(release, "2.4.10"))
        assertNull(Release.pick(release, "2.5.0"))
    }
}
