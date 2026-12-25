package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.ui.ConfirmDialog
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard

/** Historial de escucha: se puede apagar y borrar, como en el escritorio. */
@Composable
fun HistorySection() {
    val g = LocalGraph.current
    val s by g.settings.state.collectAsState()
    val taste by g.taste.taste.collectAsState()
    var confirming by remember { mutableStateOf(false) }
    SurfaceCard {
        Text(stringResource(R.string.settings_tasteTitle), style = MaterialTheme.typography.titleLarge, color = Meis.palette.text)
        Text(stringResource(R.string.settings_tasteHint), color = Meis.palette.textMuted)
        ToggleRow(stringResource(R.string.settings_history), s.historyEnabled) { v -> g.settings.update { it.copy(historyEnabled = v) } }
        Text(stringResource(R.string.settings_historyCount, taste.plays.toString()), color = Meis.palette.text)
        PillButton(stringResource(R.string.settings_historyClear), { confirming = true }, enabled = taste.plays > 0)
    }
    if (confirming) ConfirmDialog(
        stringResource(R.string.settings_historyAsk),
        onConfirm = { confirming = false; g.taste.clear() }, onDismiss = { confirming = false },
        confirmLabel = stringResource(R.string.settings_historyClear),
    )
}
