package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.sync.SyncKeys
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Vectors produced by the desktop app (sync/keys.rs and sync/pack.rs). */
class SyncCryptoTest {
    private val secret = ByteArray(32) { 7 }
    private val link = "meisplayer-sync:1:BwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwdLsG-O"
    private val device = "0123456789abcdef0123456789abcdef"
    private val fromDesktop = "yxJhkTwYuHLsQWu5ErsFB8/zUhl1Tvh84kzraSordoWWwf9kF6JBQFNe2AAgj/KcM72lXjDb9ZFqfmZ2qizTq4+O/ws3eKJOXVnCq9y5YbK0LV6FwFOYX4eSl+8PqdSbIyATmbPPfRQn/ew2vcvyONd1W0KUYxUBkCmsYmSHZcwu1p00T3QnJlor0AWKNXU/MRgsu+nvs5gRWaLgXoREktOhuQtJEHiTiyxp1EFyXFWtLNBV1k31WhjLXJfG/l8aNz6YxXclTR2lJp/LuV/rpObRHdpO42aMeVkmeYg="

    @Test
    fun derivesTheSameNamesAsTheDesktop() {
        val keys = SyncKeys.of(secret)
        assertEquals("91c26b3f4ab8b4fb58121894fdc5a405", keys.vault)
        assertEquals("61ce97a7f04f68afa6b25c6194ef81cb6b15db0bfd0edb25836ac1f76bef6c05", keys.token)
    }

    @Test
    fun readsAndWritesTheDesktopLink() {
        assertEquals(link, SyncKeys.toLink(secret))
        assertArrayEquals(secret, SyncKeys.fromLink("  $link\n"))
        for (bad in listOf("", "meisplayer-sync:1:", link.dropLast(2), link.replaceFirst("BwcH", "BwcI"), "https://example.com")) {
            assertNull(bad, SyncKeys.fromLink(bad))
        }
    }

    @Test
    fun opensWhatTheDesktopSealed() {
        val state = JSONObject(SyncKeys.of(secret).open(device, fromDesktop)!!)
        assertEquals("PC", state.getString("name"))
        assertEquals("Canción", state.getJSONObject("resume").getJSONArray("tracks").getJSONObject(0).getString("title"))
    }

    @Test
    fun opensOnlyItsOwnSlot() {
        val keys = SyncKeys.of(secret)
        val sealed = keys.seal(device, """{"name":"phone"}""")
        assertEquals("""{"name":"phone"}""", keys.open(device, sealed))
        assertNull(keys.open("f".repeat(32), sealed))
        assertNull(keys.open(device, "bm90IHNlYWxlZA=="))
    }
}
