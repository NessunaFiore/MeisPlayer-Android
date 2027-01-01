package com.nessunafiore.meisplayer.core.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/** Un trabajo que no se hace dos veces a la vez: lo que se pide mientras está en marcha lo repite al terminar. */
class Rerun(private val scope: CoroutineScope, private val work: suspend () -> Unit) {
    private val asked = AtomicBoolean(false)
    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    fun ask() {
        asked.set(true)
        if (!_running.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            try {
                while (asked.getAndSet(false)) work()
            } finally {
                _running.value = false
            }
            // Pudo pedirse justo entre la última vuelta y el cierre.
            if (asked.get()) ask()
        }
    }
}
