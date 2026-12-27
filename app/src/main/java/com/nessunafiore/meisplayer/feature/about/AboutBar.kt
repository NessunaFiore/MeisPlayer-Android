package com.nessunafiore.meisplayer.feature.about

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.BuildConfig
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.update.UpdateState

/** «Acerca de», siempre a la vista al pie de Configuración; cambia de texto y color si hay versión nueva. */
@Composable
fun AboutBar(onOpen: () -> Unit) {
    val updater = LocalGraph.current.updater
    val state by updater.state.collectAsState()
    LaunchedEffect(Unit) { updater.checkQuietly() }
    val found = (state as? UpdateState.Available)?.release
    val p = Meis.palette
    val ink = if (found != null) p.onAccent else p.text
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.s3, vertical = Space.s2).clip(Radius.lg)
            .background(if (found != null) p.accent else p.surface).border(1.dp, p.border, Radius.lg)
            .clickable(onClick = onOpen).padding(horizontal = Space.s4, vertical = Space.s2),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3),
    ) {
        Icon(if (found != null) Icons.Rounded.Download else Icons.Rounded.Info, null, tint = ink)
        Column(Modifier.weight(1f)) {
            Text(if (found != null) stringResource(R.string.update_ready, found.version) else stringResource(R.string.nav_about), color = ink, style = MaterialTheme.typography.titleMedium)
            Text(
                if (found != null) stringResource(R.string.update_see) else stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                color = if (found != null) ink else p.textMuted, style = MaterialTheme.typography.bodySmall,
            )
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = ink)
    }
}
