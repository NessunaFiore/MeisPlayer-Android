package com.nessunafiore.meisplayer.core.util

import kotlinx.coroutines.CancellationException

/** Estado de algo que se carga: las pantallas dibujan uno de estos casos. */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data object Failed : Load<Nothing>
    data class Done<T>(val data: T) : Load<T>
}

/** Ejecuta [block] y convierte un error en [Load.Failed]; una cancelación sigue su curso. */
suspend fun <T> load(block: suspend () -> T): Load<T> =
    try { Load.Done(block()) } catch (e: CancellationException) { throw e } catch (e: Exception) { Load.Failed }
