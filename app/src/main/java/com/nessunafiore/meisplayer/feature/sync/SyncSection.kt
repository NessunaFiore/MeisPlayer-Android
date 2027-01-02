package com.nessunafiore.meisplayer.feature.sync

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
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
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard

/** Settings: continue on your other devices, over any network. */
@Composable
fun SyncSection() {
    val vm = syncViewModel()
    val state by vm.state.collectAsState()
    val p = Meis.palette
    val context = LocalContext.current
    SurfaceCard {
        Text(stringResource(R.string.sync_title), style = MaterialTheme.typography.titleLarge, color = p.text)
        if (state.linked) {
            val status = when {
                state.failed -> R.string.sync_failed
                state.synced -> R.string.sync_upToDate
                else -> R.string.sync_waiting
            }
            Text(stringResource(status), color = if (state.failed) p.danger else p.textMuted)
            PillButton(stringResource(R.string.sync_now), vm::now, primary = true)
            PillButton(stringResource(R.string.sync_copyLink), {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                // The link is the group's secret: keep it out of previews and clipboard histories.
                val clip = ClipData.newPlainText("MeisPlayer", vm.link())
                clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
                clipboard.setPrimaryClip(clip)
            })
            PillButton(stringResource(R.string.sync_leave), vm::leave)
            return@SurfaceCard
        }
        if (state.moved) Text(stringResource(R.string.sync_moved), color = p.danger)
        Text(stringResource(R.string.sync_hint), color = p.textMuted)
        PillButton(stringResource(R.string.sync_scan), { vm.scan(context) }, icon = Icons.Rounded.QrCodeScanner, primary = true)
        OutlinedTextField(vm.typed, { vm.typed = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.sync_link)) })
        PillButton(stringResource(R.string.sync_join), { vm.join() }, enabled = vm.typed.isNotBlank())
        PillButton(stringResource(R.string.sync_create), vm::create)
        if (vm.badLink) Text(stringResource(R.string.sync_badLink), color = p.danger)
        if (vm.noScanner) Text(stringResource(R.string.sync_noScanner), color = p.textMuted)
    }
}
