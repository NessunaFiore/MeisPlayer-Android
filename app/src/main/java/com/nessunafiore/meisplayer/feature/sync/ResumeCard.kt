package com.nessunafiore.meisplayer.feature.sync

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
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
import com.nessunafiore.meisplayer.core.util.formatDuration

/** "Continue where you left off", above the mini player. It never starts on its own. */
@Composable
fun ResumeCard() {
    val vm = syncViewModel()
    val state by vm.state.collectAsState()
    val offer = state.offer ?: return
    val first = offer.tracks.first()
    val p = Meis.palette
    SurfaceCard(Modifier.padding(horizontal = Space.s4, vertical = Space.s2)) {
        Text(stringResource(R.string.sync_resumeFrom, offer.device), color = p.textMuted)
        Text("${first.title} - ${first.artist} (${formatDuration(offer.positionMs)})", color = p.text)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            PillButton(stringResource(R.string.sync_continue), { vm.answer(true) }, primary = true)
            PillButton(stringResource(R.string.sync_notNow), { vm.answer(false) })
        }
    }
}
