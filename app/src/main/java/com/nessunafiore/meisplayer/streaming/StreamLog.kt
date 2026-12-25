package com.nessunafiore.meisplayer.streaming

import android.util.Log

/** Tiempos de cada paso del streaming en logcat (etiqueta MeisStream). Sin direcciones, cookies ni tokens. */
object StreamLog {
    fun line(text: String) { runCatching { Log.i("MeisStream", text) } }

    inline fun <T> timed(step: String, block: () -> T): T {
        val start = System.nanoTime()
        try {
            return block().also { line("$step ok ${(System.nanoTime() - start) / 1_000_000} ms") }
        } catch (e: Throwable) {
            line("$step fallo ${(System.nanoTime() - start) / 1_000_000} ms ${StreamTrace.describe(e)}")
            throw e
        }
    }
}
