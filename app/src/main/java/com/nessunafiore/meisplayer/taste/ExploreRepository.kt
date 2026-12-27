package com.nessunafiore.meisplayer.taste

import com.nessunafiore.meisplayer.core.i18n.Language
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.streaming.Shelf
import com.nessunafiore.meisplayer.streaming.YtMusic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ExploreFeed(
    val loading: Boolean = true,
    val youtube: List<Shelf> = emptyList(),
) {
    val empty get() = youtube.isEmpty()
}

/** Contenido remoto de Explorar. Vive fuera de la pantalla para no recargar al cambiar de pestaña. */
class ExploreRepository(
    private val scope: CoroutineScope, private val yt: YtMusic, private val settings: SettingsStore,
    /** Perfil de YouTube con el que se carga; null sin sesión. */
    private val profile: () -> String?,
) {
    private val _feed = MutableStateFlow(ExploreFeed())
    val feed: StateFlow<ExploreFeed> = _feed.asStateFlow()
    private var loadedAt = 0L
    private var loadedFor: Any? = null
    private var job: Job? = null

    private fun language() = (settings.value.language ?: Language.ES).code

    /** Carga si no hay nada, si pasó un rato o si cambiaron la cuenta, el idioma o el ajuste de YouTube. */
    @Synchronized
    fun refresh(force: Boolean = false): Job? {
        val key = Triple(settings.value.youtube, language(), profile())
        val fresh = System.currentTimeMillis() - loadedAt < FRESH_MS && loadedFor == key
        if (fresh && !force && (job?.isActive == true || !_feed.value.empty)) return job
        // Lo de otra cuenta, u otro idioma, no se conserva.
        val same = loadedFor == key
        loadedAt = System.currentTimeMillis(); loadedFor = key
        job?.cancel()
        val shown = if (same) _feed.value else ExploreFeed()
        _feed.value = shown.copy(loading = true)
        // Si no llegó nada (sin conexión) se conserva lo que ya se veía.
        job = scope.launch { val loaded = load(); _feed.value = if (loaded.empty) shown.copy(loading = false) else loaded }
        return job
    }

    private suspend fun load(): ExploreFeed =
        ExploreFeed(false, if (settings.value.youtube) runCatching { yt.home(language()) }.getOrDefault(emptyList()) else emptyList())

    private companion object { const val FRESH_MS = 10 * 60_000L }
}
