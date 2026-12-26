package com.nessunafiore.meisplayer.feature.party

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCodeScanner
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
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.feature.settings.ToggleRow

@Composable
fun OnlineStart() {
    val g = LocalGraph.current
    val vm = graphViewModel { OnlineViewModel(online, party, account, settings) }
    val account by g.account.state.collectAsState()
    val context = LocalContext.current
    val p = Meis.palette
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        Text(stringResource(R.string.online_intro), color = p.textMuted)
        OutlinedTextField(vm.name, { vm.name = it.take(24) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.online_name)) })
        if (account.profile?.photo != null) ToggleRow(stringResource(R.string.online_photo), vm.photo) { vm.photo = it }
        PillButton(stringResource(R.string.online_create), { vm.create() }, primary = true, enabled = !vm.busy)
        OutlinedTextField(vm.code, { vm.code = it.uppercase().take(9) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.online_code)) })
        PillButton(stringResource(R.string.online_join), { vm.join() }, enabled = !vm.busy && vm.code.count(Char::isLetterOrDigit) == 8)
        PillButton(stringResource(R.string.online_scan), { vm.scan(context) }, icon = Icons.Rounded.QrCodeScanner, enabled = !vm.busy)
        Text(stringResource(R.string.online_replaces), color = p.textMuted)
        when (vm.problem) {
            OnlineViewModel.Problem.BAD_CODE -> R.string.online_badCode
            OnlineViewModel.Problem.OTHER_QR -> R.string.online_badQr
            OnlineViewModel.Problem.NO_SCANNER -> R.string.link_noScanner
            OnlineViewModel.Problem.NETWORK -> R.string.online_network
            null -> null
        }?.let { Text(stringResource(it), color = p.danger) }
    }
}
