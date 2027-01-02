package com.nessunafiore.meisplayer.feature.settings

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
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard

/** Historial de escucha, que se puede apagar y borrar como en el escritorio, y las letras, que se piden a internet. */
@Composable
fun PrivacySection() {
    val prefs = settingsViewModel()
    val tastes = tasteViewModel()
    val s by prefs.state.collectAsState()
    val taste by tastes.taste.collectAsState()
    var confirming by remember { mutableStateOf(false) }
    SurfaceCard {
        Text(stringResource(R.string.settings_tasteHint), color = Meis.palette.textMuted)
        ToggleRow(stringResource(R.string.settings_history), s.historyEnabled) { v -> prefs.update { it.copy(historyEnabled = v) } }
        Text(stringResource(R.string.settings_historyCount, taste.plays.toString()), color = Meis.palette.text)
        PillButton(stringResource(R.string.settings_historyClear), { confirming = true }, enabled = taste.plays > 0)
    }
    SurfaceCard { ToggleRow(stringResource(R.string.settings_lyricsOnline), s.lyricsOnline) { v -> prefs.update { it.copy(lyricsOnline = v) } } }
    if (confirming) ConfirmDialog(
        stringResource(R.string.settings_historyAsk),
        onConfirm = { confirming = false; tastes.clear() }, onDismiss = { confirming = false },
        confirmLabel = stringResource(R.string.settings_historyClear),
    )
}
