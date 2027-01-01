package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.core.util.Rerun
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class RerunTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Varias peticiones durante una vuelta dan una sola vuelta más, y ninguna a la vez. */
    @Test
    fun whatIsAskedMeanwhileRunsAfterwards() = runBlocking {
        val turns = AtomicInteger()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val job = Rerun(scope) { turns.incrementAndGet(); started.complete(Unit); release.await() }
        job.ask()
        withTimeout(5_000) { started.await() }
        repeat(3) { job.ask() }
        assertEquals(1, turns.get())
        release.complete(Unit)
        withTimeout(5_000) { job.running.first { !it } }
        assertEquals(2, turns.get())
    }

    /** Nada pedido se pierde, aunque llegue justo al cerrar. */
    @Test
    fun nothingAskedIsLost() = runBlocking {
        val asked = AtomicInteger()
        val seen = AtomicInteger()
        val job = Rerun(scope) { seen.set(asked.get()) }
        repeat(20_000) { asked.incrementAndGet(); job.ask() }
        withTimeout(5_000) { while (seen.get() != asked.get()) kotlinx.coroutines.delay(5) }
        assertEquals(20_000, seen.get())
    }
}
