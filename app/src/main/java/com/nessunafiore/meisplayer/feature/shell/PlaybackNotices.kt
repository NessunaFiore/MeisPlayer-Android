package com.nessunafiore.meisplayer.feature.shell

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.ConfirmDialog
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.player.Connection
import com.nessunafiore.meisplayer.streaming.StreamException.Kind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Avisos cuando una canción no carga: una frase corta. Lo técnico queda en el registro (MeisStream). */
@Composable
fun PlaybackNotices(snack: SnackbarHostState, onLogin: () -> Unit) {
    val graph = LocalGraph.current
    val scope = rememberCoroutineScope()
    val messages = mapOf(
        Kind.BOT_CHECK to stringResource(R.string.error_botCheck),
        Kind.UNPLAYABLE to stringResource(R.string.error_unplayable),
        Kind.NETWORK to stringResource(R.string.error_networkStream),
        Kind.UNKNOWN to stringResource(R.string.error_playFailed),
    )
    val retrying = stringResource(R.string.error_offlineRetry)
    val lost = stringResource(R.string.error_offline)
    var askLogin by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        graph.resolver.failures.collect { kind ->
            when {
                // De los cortes avisa el reproductor, que es quien sabe si se está reintentando.
                kind == Kind.OFFLINE -> Unit
                // Bloqueo anti-robot sin sesión: se ofrece iniciarla en vez de solo avisar.
                kind == Kind.BOT_CHECK && !graph.innerTube.hasSession() -> askLogin = true
                else -> messages[kind]?.let { scope.launch { snack.showSnackbar(it, withDismissAction = true, duration = SnackbarDuration.Long) } }
            }
        }
    }

    val connection by graph.connection.state.collectAsState()
    val ui by graph.player.ui.collectAsState()
    val waiting = connection == Connection.RETRYING && ui.loading
    // Al volver la conexión el efecto se cancela y el aviso se quita solo.
    LaunchedEffect(waiting) {
        if (!waiting) return@LaunchedEffect
        delay(NOTICE_AFTER_MS)
        while (true) { snack.showSnackbar(retrying, duration = SnackbarDuration.Long); delay(NOTICE_AFTER_MS) }
    }
    LaunchedEffect(connection) { if (connection == Connection.LOST) snack.showSnackbar(lost, withDismissAction = true, duration = SnackbarDuration.Long) }

    if (askLogin) ConfirmDialog(
        stringResource(R.string.login_needed), onConfirm = { askLogin = false; onLogin() }, onDismiss = { askLogin = false },
        confirmLabel = stringResource(R.string.settings_cookies),
    )
}

private const val NOTICE_AFTER_MS = 1_000L
