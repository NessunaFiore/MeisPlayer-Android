package com.nessunafiore.meisplayer.feature.about

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.BuildConfig
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import com.nessunafiore.meisplayer.update.UpdateState

/** Botón Actualizar: busca, descarga e instala la última versión sin salir de la app. */
@Composable
fun UpdateCard() {
    val updater = LocalGraph.current.updater
    val state by updater.state.collectAsState()
    val context = LocalContext.current
    val p = Meis.palette
    SurfaceCard {
        Text(stringResource(R.string.update_title), style = MaterialTheme.typography.titleLarge, color = p.text)
        Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), color = p.textMuted)
        when (val s = state) {
            is UpdateState.Available -> {
                Text(stringResource(R.string.update_available, s.release.version), color = p.text)
                Text(stringResource(if (updater.canInstall()) R.string.update_hint else R.string.update_permission), color = p.textMuted)
                PillButton(stringResource(R.string.update_install), {
                    if (updater.canInstall()) updater.install(s.release) else runCatching { context.startActivity(updater.permissionIntent()) }
                }, primary = true)
            }
            is UpdateState.Downloading -> Text(stringResource(R.string.update_downloading, s.percent), color = p.text)
            UpdateState.Installing -> Text(stringResource(R.string.update_installing), color = p.text)
            UpdateState.Checking -> Text(stringResource(R.string.update_checking), color = p.textMuted)
            else -> {
                if (s == UpdateState.Latest) Text(stringResource(R.string.update_latest), color = p.success)
                if (s == UpdateState.Failed) Text(stringResource(R.string.update_failed), color = p.danger)
                PillButton(stringResource(R.string.update_check), { updater.check() }, primary = true)
            }
        }
    }
}
