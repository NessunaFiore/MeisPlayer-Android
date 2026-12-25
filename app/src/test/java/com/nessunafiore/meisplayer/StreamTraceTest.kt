package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.streaming.StreamException
import com.nessunafiore.meisplayer.streaming.StreamTrace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.IOException

class StreamTraceTest {
    @Test
    fun explainsEachStepWithoutSecrets() {
        val trace = StreamTrace()
        trace.add("pagina", IOException("HTTP 429"))
        trace.add("directo", StreamException(StreamException.Kind.BOT_CHECK))
        assertEquals("pagina: IOException HTTP 429 · directo: BOT_CHECK", trace.toString())
        val leaked = StreamTrace.describe(IOException("bad https://x.test/a?pot=SECRETO token AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"))
        assertFalse("SECRETO" in leaked || "AAAA" in leaked)
    }
}
