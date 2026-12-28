package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.ConnectionWatch
import com.nessunafiore.meisplayer.streaming.ResolvedStream
import com.nessunafiore.meisplayer.streaming.StreamException
import com.nessunafiore.meisplayer.streaming.StreamException.Kind
import com.nessunafiore.meisplayer.streaming.StreamResolver
import com.nessunafiore.meisplayer.streaming.isOffline
import com.nessunafiore.meisplayer.streaming.method.StreamMethod
import com.nessunafiore.meisplayer.streaming.source.MusicCatalog
import com.nessunafiore.meisplayer.streaming.source.MusicCollection
import com.nessunafiore.meisplayer.streaming.source.MusicSource
import com.nessunafiore.meisplayer.streaming.source.SourceId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.UnknownHostException

private class FakeMethod(name: String, private val audius: Boolean = false, private val error: Exception? = null, private val rest: Boolean = false) : StreamMethod(name) {
    var calls = 0
    var rejected = 0
    override fun handles(videoId: String) = if (audius) !super.handles(videoId) else super.handles(videoId)
    override fun onRejected() { rejected++ }
    override suspend fun resolve(videoId: String): ResolvedStream {
        calls++
        if (rest) pause()
        error?.let { throw it }
        return ResolvedStream("http://x/$name", System.currentTimeMillis() + 3_600_000, 10, "audio/mp4", "ua", 10)
    }
}

private class FakeSource(override val id: SourceId, private val audius: Boolean, override val enabled: Boolean = true) : MusicSource {
    override suspend fun search(query: String) = emptyList<Track>()
    override fun handles(track: Track) = track.isAudius == audius
    override suspend fun similarTo(track: Track) = listOf(Track(id.name, id.name, ""))
    override fun opens(collectionId: String) = collectionId.startsWith("audius:") == audius
    override suspend fun collection(collectionId: String, title: String) = MusicCollection(id.name, "", null, emptyList())
}

class StreamResolverTest {
    @Test
    fun triesInOrderAndRemembersTheAnswer() = runBlocking {
        val broken = FakeMethod("a", error = StreamException(Kind.BOT_CHECK))
        val good = FakeMethod("b")
        val unused = FakeMethod("c")
        val resolver = StreamResolver(listOf(broken, good, unused))
        assertEquals("http://x/b", resolver.resolve("id").url)
        resolver.resolve("id")
        assertEquals(listOf(1, 1, 0), listOf(broken.calls, good.calls, unused.calls))
        resolver.forget("id")
        resolver.resolve("id")
        assertEquals(2, good.calls)
        assertEquals(1, good.rejected)
    }

    @Test
    fun audiusSongsNeverTouchYoutube() = runBlocking {
        val audius = FakeMethod("audius", audius = true)
        val youtube = FakeMethod("yt")
        val resolver = StreamResolver(listOf(audius, youtube))
        assertEquals("http://x/audius", resolver.resolve(Track.AUDIUS_PREFIX + "1").url)
        assertEquals("http://x/yt", resolver.resolve("1").url)
        assertEquals(listOf(1, 1), listOf(audius.calls, youtube.calls))
    }

    @Test
    fun reportsTheReasonAndSkipsPausedMethods() {
        val blocked = FakeMethod("a", error = StreamException(Kind.BOT_CHECK), rest = true)
        val last = FakeMethod("b", error = IOException("x"))
        val resolver = StreamResolver(listOf(blocked, last))
        fun fail() = assertThrows(StreamException::class.java) { runBlocking { resolver.resolve("id") } }
        assertEquals(Kind.BOT_CHECK, fail().kind)
        assertEquals(Kind.UNKNOWN, fail().kind)
        assertEquals(listOf(1, 2), listOf(blocked.calls, last.calls))
    }

    @Test
    fun tellsNoInternetFromAnAnswer() {
        fun kind(vararg errors: Exception) = assertThrows(StreamException::class.java) {
            runBlocking { StreamResolver(errors.mapIndexed { i, e -> FakeMethod("$i", error = e) }).resolve("id") }
        }.kind
        val noDns = UnknownHostException("www.youtube.com")
        assertEquals(Kind.OFFLINE, kind(noDns, IOException("HTTP 599"), IOException("ytdlp")))
        assertEquals(Kind.UNPLAYABLE, kind(noDns, StreamException(Kind.UNPLAYABLE)))
        assertEquals(Kind.UNKNOWN, kind(IOException("HTTP 500")))
        assertTrue(isOffline(IOException(StreamException(Kind.OFFLINE))))
        assertFalse(isOffline(StreamException(Kind.BOT_CHECK)))
    }

    @Test
    fun waitsLongerEachTimeAndThenGivesUp() {
        val waits = (1..10).map { ConnectionWatch().nextDelay(it) }
        val given = waits.filterNotNull()
        assertEquals(given.sorted(), given)
        assertEquals(waits.take(given.size), given)
        assertTrue(given.size in 3..9 && given.sum() in 30_000..90_000)
    }

    @Test
    fun cancellingStopsTheChain() {
        val next = FakeMethod("b")
        val resolver = StreamResolver(listOf(FakeMethod("a", error = CancellationException("x")), next))
        assertThrows(CancellationException::class.java) { runBlocking { resolver.resolve("id") } }
        assertEquals(0, next.calls)
    }

    @Test
    fun catalogPicksTheRightSource() = runBlocking {
        val song = Track("1", "a", "b")
        val both = MusicCatalog(listOf(FakeSource(SourceId.AUDIUS, true), FakeSource(SourceId.YOUTUBE, false)))
        assertEquals("YOUTUBE", both.similarTo(song).first().id)
        assertEquals("AUDIUS", both.similarTo(song.copy(videoId = Track.AUDIUS_PREFIX + "1")).first().id)
        assertEquals("AUDIUS", both.collection("audius:genre:Pop", "").title)
        val off = MusicCatalog(listOf(FakeSource(SourceId.AUDIUS, true), FakeSource(SourceId.YOUTUBE, false, enabled = false)))
        assertEquals(emptyList<Track>(), off.similarTo(song))
        assertEquals(1, off.enabled.size)
    }
}
