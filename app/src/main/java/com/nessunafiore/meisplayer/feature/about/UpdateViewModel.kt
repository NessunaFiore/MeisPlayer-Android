package com.nessunafiore.meisplayer.feature.about

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.update.Release
import com.nessunafiore.meisplayer.update.UpdateState
import com.nessunafiore.meisplayer.update.Updater

/** Versiones de la app; [ytdlp] da la del motor de descargas, que solo se arranca si se pregunta. */
class UpdateViewModel(private val updater: Updater, private val ytdlp: suspend () -> String?) : ViewModel() {
    val state = updater.state

    fun check() { updater.check() }
    /** Al llegar desde la notificación: no interrumpe una descarga en marcha. */
    fun checkIfIdle() { if (state.value == UpdateState.Idle) updater.check() }
    fun checkQuietly() { updater.checkQuietly() }
    fun canInstall() = updater.canInstall()
    fun permissionIntent() = updater.permissionIntent()
    fun install(release: Release) { updater.install(release) }
    suspend fun ytdlpVersion(): String? = runCatching { ytdlp() }.getOrNull()
}

@Composable
fun updateViewModel() = graphViewModel { UpdateViewModel(updater) { python.ytdlpVersion() } }
