package com.nessunafiore.meisplayer.feature.sync

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard

/** This phone was removed from another device. It stays in sight until the user reads it. */
@Composable
fun MovedCard() {
    val vm = syncViewModel()
    val state by vm.state.collectAsState()
    if (!state.moved) return
    val p = Meis.palette
    SurfaceCard(Modifier.padding(horizontal = Space.s4, vertical = Space.s2)) {
        Text(stringResource(R.string.sync_moved), style = MaterialTheme.typography.titleMedium, color = p.text)
        Text(stringResource(R.string.sync_movedHint), color = p.textMuted)
        PillButton(stringResource(R.string.sync_understood), vm::understood, primary = true)
    }
}
