package com.nessunafiore.meisplayer.feature.downloads

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.data.db.DownloadRow
import com.nessunafiore.meisplayer.data.db.DownloadStatus
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.model.Track

@Composable
fun DownloadItem(r: DownloadRow) {
    val player = playerViewModel()
    val manager = downloadsViewModel()
    val p = Meis.palette
    Row(
        Modifier.fillMaxWidth().then(if (r.status == DownloadStatus.DONE && r.uri != null) Modifier.clickable {
            player.playNow(Track("local:dl:${r.id}", r.title, r.artist, r.album, r.durationMs, r.uri, null, r.cover))
        } else Modifier).padding(horizontal = Space.s4, vertical = Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(r.cover, 48.dp, shape = Radius.sm)
        Column(Modifier.weight(1f).padding(horizontal = Space.s3)) {
            Ellipsis(r.title, bold = true)
            Ellipsis(r.artist, color = p.textMuted)
            when (r.status) {
                DownloadStatus.RUNNING -> LinearProgressIndicator({ r.progress / 100f }, Modifier.fillMaxWidth().padding(top = Space.s1), color = p.accent, trackColor = p.track)
                else -> Text(stringResource(statusLabel(r.status)), color = if (r.status == DownloadStatus.FAILED) p.danger else p.textMuted, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            }
        }
        if (r.finished) IconBtn(Icons.Rounded.Refresh, stringResource(R.string.downloads_redownload), { manager.retry(listOf(r.id)) })
        if (r.status != DownloadStatus.RUNNING) IconBtn(Icons.Rounded.Close, stringResource(R.string.common_delete), { manager.remove(r.id) }, tint = p.textMuted)
    }
}

private fun statusLabel(s: String) = when (s) {
    DownloadStatus.PENDING -> R.string.status_pending
    DownloadStatus.DONE -> R.string.status_completed
    DownloadStatus.SKIPPED -> R.string.status_skipped
    DownloadStatus.FAILED -> R.string.status_error
    else -> R.string.status_downloading
}

/** Ya no está en la cola: terminó, ya estaba o falló. */
val DownloadRow.finished get() = status != DownloadStatus.PENDING && status != DownloadStatus.RUNNING
