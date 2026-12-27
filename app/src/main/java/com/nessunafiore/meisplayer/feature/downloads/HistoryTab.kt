package com.nessunafiore.meisplayer.feature.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Chip
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.data.db.DownloadStatus

/** Todo lo que ya se pidió, con su resultado. */
@Composable
fun HistoryTab() {
    val g = LocalGraph.current
    val rows by g.downloads.rows.collectAsState()
    var text by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }
    var confirming by remember { mutableStateOf(false) }
    val all = rows.filter { it.finished }
    if (all.isEmpty()) return EmptyState(stringResource(R.string.downloads_nothing))
    val found = all.matching(text, filter)
    val padded = Modifier.padding(horizontal = Space.s4)
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Space.s2)) {
        item("text") {
            OutlinedTextField(text, { text = it }, padded.fillMaxWidth(), singleLine = true, placeholder = { Text(stringResource(R.string.downloads_filterText)) })
        }
        item("status") {
            Row(padded, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                HistoryFilter.entries.forEach { Chip(stringResource(it.label), filter == it, { filter = it }) }
            }
        }
        item("clear") {
            PillButton(stringResource(if (confirming) R.string.downloads_historyConfirm else R.string.downloads_historyClear), {
                if (confirming) g.downloads.clearFinished()
                confirming = !confirming
            }, padded)
        }
        if (found.isEmpty()) item("none") { Text(stringResource(R.string.search_noResults), padded, color = Meis.palette.textMuted) }
        items(found, key = { it.id }) { DownloadItem(it) }
    }
}

/** Los fallos, para volver a intentarlos juntos o uno a uno. */
@Composable
fun ReportsTab() {
    val g = LocalGraph.current
    val rows by g.downloads.rows.collectAsState()
    val failed = rows.filter { it.status == DownloadStatus.FAILED }
    if (failed.isEmpty()) return EmptyState(stringResource(R.string.downloads_noFailures))
    LazyColumn(Modifier.fillMaxSize()) {
        item("retry") {
            PillButton(stringResource(R.string.downloads_retryAll), { g.downloads.retry(failed.map { it.id }) }, Modifier.padding(horizontal = Space.s4, vertical = Space.s2), primary = true)
        }
        items(failed, key = { it.id }) { DownloadItem(it) }
    }
}
