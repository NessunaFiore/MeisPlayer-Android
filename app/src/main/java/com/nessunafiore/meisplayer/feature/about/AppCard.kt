package com.nessunafiore.meisplayer.feature.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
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
import com.nessunafiore.meisplayer.update.UpdateState

/** La app y su versión, al comienzo de Configuración; abre «Acerca de» y cambia de color si hay una versión nueva. */
@Composable
fun AppCard(onOpen: () -> Unit) {
    val updater = updateViewModel()
    val state by updater.state.collectAsState()
    LaunchedEffect(Unit) { updater.checkQuietly() }
    val found = (state as? UpdateState.Available)?.release
    val p = Meis.palette
    Row(
        Modifier.fillMaxWidth().clip(Radius.lg)
            .background(p.surface).border(1.dp, if (found != null) p.accent else p.border, Radius.lg)
            .clickable(onClick = onOpen).padding(Space.s4),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s4),
    ) {
        Image(painterResource(R.drawable.ic_mei_app), null, Modifier.size(60.dp).clip(Radius.md))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), color = p.text, style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), color = p.textMuted)
            Text(
                if (found != null) stringResource(R.string.update_ready, found.version) else stringResource(R.string.nav_about),
                color = p.accent, style = MaterialTheme.typography.labelMedium,
            )
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = p.textMuted)
    }
}
