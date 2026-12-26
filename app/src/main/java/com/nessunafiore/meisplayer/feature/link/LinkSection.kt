package com.nessunafiore.meisplayer.feature.link

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.ui.Chip
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.feature.settings.FlowChips

/** Ajustes: vincular con MeisPlayer de PC por la red Wi-Fi. */
@Composable
fun LinkSection() {
    val g = LocalGraph.current
    val state by g.link.state.collectAsState()
    val vm = graphViewModel { LinkViewModel(link) }
    val p = Meis.palette
    val context = LocalContext.current
    SurfaceCard {
        Text(stringResource(R.string.link_title), style = MaterialTheme.typography.titleLarge, color = p.text)
        if (state.paired) {
            if (state.online) LinkAnimation(true, stringResource(R.string.link_connected))
            Text(stringResource(if (state.online) R.string.link_onlineWith else R.string.link_offlineWith, state.pcName.orEmpty()), color = if (state.online) p.success else p.textMuted)
            if (!state.online) Text(stringResource(R.string.link_offlineHint), color = p.textMuted)
            PillButton(stringResource(R.string.link_forget), g.link::forget)
            return@SurfaceCard
        }
        Text(stringResource(R.string.link_hint), color = p.textMuted)
        PillButton(stringResource(R.string.link_scan), { vm.scan(context) }, icon = Icons.Rounded.QrCodeScanner, primary = true, enabled = !vm.busy)
        Text(stringResource(R.string.link_noCamera), color = p.textMuted)
        PillButton(stringResource(if (vm.busy) R.string.link_searching else R.string.link_search), { vm.search() }, enabled = !vm.busy)
        if (vm.found.isNotEmpty()) FlowChips { for (pc in vm.found) Chip(pc.name, vm.chosen == pc, { vm.chosen = pc; vm.address = "" }) }
        OutlinedTextField(vm.address, { vm.address = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.link_address)) }, placeholder = { Text("192.168.1.20:47813") })
        OutlinedTextField(vm.code, { vm.code = it.uppercase().take(9) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.link_code)) })
        PillButton(
            stringResource(R.string.link_pair), { vm.pair() }, primary = true,
            enabled = !vm.busy && (vm.chosen != null || vm.address.isNotBlank()) && vm.code.count(Char::isLetterOrDigit) == 8,
        )
        if (vm.busy) LinkAnimation(false, stringResource(R.string.link_connecting))
        when (vm.problem) {
            LinkViewModel.Problem.NOT_FOUND -> Text(stringResource(R.string.link_notFound), color = p.textMuted)
            LinkViewModel.Problem.BAD_CODE -> Text(stringResource(R.string.link_badCode), color = p.danger)
            LinkViewModel.Problem.FAILED -> Text(stringResource(R.string.link_failed), color = p.danger)
            LinkViewModel.Problem.NO_SCANNER -> Text(stringResource(R.string.link_noScanner), color = p.textMuted)
            LinkViewModel.Problem.OTHER_QR -> Text(stringResource(R.string.link_otherQr), color = p.danger)
            null -> Unit
        }
    }
}
