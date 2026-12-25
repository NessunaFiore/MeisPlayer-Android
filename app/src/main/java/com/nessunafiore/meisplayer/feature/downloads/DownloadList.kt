package com.nessunafiore.meisplayer.feature.downloads

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.data.db.DownloadRow
import com.nessunafiore.meisplayer.data.db.DownloadStatus
import com.nessunafiore.meisplayer.model.Track

/** Cola (pendientes y en curso) o historial (terminadas, falladas y las que ya estaban). */
@Composable
fun DownloadList(history: Boolean) {
    val g = LocalGraph.current
    val all by g.downloads.rows.collectAsState()
    val paused by g.downloads.paused.collectAsState()
    val rows = all.filter { (it.status == DownloadStatus.PENDING || it.status == DownloadStatus.RUNNING) != history }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            if (!history && rows.isNotEmpty()) {
                if (paused) PillButton(stringResource(R.string.downloads_resume), { g.downloads.resume() }, icon = Icons.Rounded.PlayArrow, primary = true)
                else PillButton(stringResource(R.string.downloads_stop), { g.downloads.pause() }, icon = Icons.Rounded.Pause)
            }
            if (history && rows.isNotEmpty()) PillButton(stringResource(R.string.downloads_historyClear), { g.downloads.clearFinished() })
        }
        if (rows.isEmpty()) { EmptyState(stringResource(R.string.downloads_nothing)); return }
        LazyColumn(Modifier.fillMaxSize()) { items(rows, key = { it.id }) { RowItem(it) } }
    }
}

@Composable
private fun RowItem(r: DownloadRow) {
    val g = LocalGraph.current
    val p = Meis.palette
    Row(
        Modifier.fillMaxWidth().then(if (r.status == DownloadStatus.DONE && r.uri != null) Modifier.clickable {
            g.player.playNow(Track("local:dl:${r.id}", r.title, r.artist, r.album, r.durationMs, r.uri, null, r.cover))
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
        if (r.status == DownloadStatus.FAILED) IconBtn(Icons.Rounded.Refresh, stringResource(R.string.downloads_retry), { g.downloads.retry(r.id) })
        if (r.status != DownloadStatus.RUNNING) IconBtn(Icons.Rounded.Close, stringResource(R.string.common_delete), { g.downloads.remove(r.id) }, tint = p.textMuted)
    }
}

private fun statusLabel(s: String) = when (s) {
    DownloadStatus.PENDING -> R.string.status_pending
    DownloadStatus.DONE -> R.string.status_completed
    DownloadStatus.SKIPPED -> R.string.status_skipped
    DownloadStatus.FAILED -> R.string.downloads_failed
    else -> R.string.status_downloading
}
