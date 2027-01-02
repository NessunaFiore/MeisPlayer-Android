package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.ConfirmDialog
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import com.nessunafiore.meisplayer.core.util.formatSize

/** Espacio ocupado, repartido entre descargas y caché, y el botón que limpia solo la caché. */
@Composable
fun StorageSection() {
    val vm = storageViewModel()
    val use by vm.use.collectAsState()
    var confirming by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.measure() }
    val p = Meis.palette
    val parts = listOf(
        Part(R.string.nav_downloads, use?.downloads, p.accent),
        Part(R.string.settings_audioCache, use?.songs, p.accent.copy(alpha = 0.5f)),
        Part(R.string.settings_storageCovers, use?.covers, p.textMuted),
    )
    SurfaceCard {
        Text(stringResource(R.string.settings_storageUsed), color = p.textMuted)
        Text(use?.total?.let(::formatSize) ?: "…", style = MaterialTheme.typography.headlineMedium, color = p.text)
        Row(Modifier.fillMaxWidth().height(10.dp).clip(Radius.full).background(p.track)) {
            for (part in parts) if ((part.bytes ?: 0) > 0) Box(Modifier.weight(part.bytes!!.toFloat()).fillMaxHeight().background(part.color))
        }
        for (part in parts) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(part.color, CircleShape))
            Text(stringResource(part.label), color = p.text, modifier = Modifier.weight(1f))
            Text(part.bytes?.let(::formatSize) ?: "…", color = p.textMuted)
        }
    }
    SurfaceCard {
        Text(stringResource(R.string.settings_storageHint), color = p.textMuted)
        PillButton(stringResource(R.string.settings_clearCache), { confirming = true }, enabled = (use?.cache ?: 0) > 0)
    }
    if (confirming) ConfirmDialog(
        stringResource(R.string.settings_clearCacheAsk),
        onConfirm = { vm.clear() }, onDismiss = { confirming = false }, confirmLabel = stringResource(R.string.settings_clearCache),
    )
}

private class Part(val label: Int, val bytes: Long?, val color: Color)
