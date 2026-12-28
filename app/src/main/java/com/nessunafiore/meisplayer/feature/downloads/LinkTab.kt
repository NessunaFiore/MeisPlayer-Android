package com.nessunafiore.meisplayer.feature.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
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
import com.nessunafiore.meisplayer.core.ui.Chip
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.TrackRow
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel

/** Pegar un enlace, ver las canciones con su portada y, debajo, lo que está bajando. */
@Composable
fun LinkTab() {
    val prefs = settingsViewModel()
    val manager = downloadsViewModel()
    val toast = LocalToast.current
    val context = LocalContext.current
    val settings by prefs.state.collectAsState()
    val rows by manager.rows.collectAsState()
    val paused by manager.paused.collectAsState()
    val vm = graphViewModel { LinkViewModel(yt, downloads, spotifyImporter, library, scope) }
    val added = stringResource(R.string.toast_downloadAdded)
    val queue = rows.filterNot { it.finished }
    val padded = Modifier.padding(horizontal = Space.s4)

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        item("link") {
            OutlinedTextField(vm.link, { vm.link = it }, padded.fillMaxWidth(), readOnly = vm.searching != null, singleLine = true, placeholder = { Text(stringResource(R.string.downloads_paste)) })
        }
        item("quality") {
            Row(padded, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                Chip(stringResource(R.string.downloads_qualityBest), settings.downloadQuality == "best", { prefs.update { it.copy(downloadQuality = "best") } })
                Chip(stringResource(R.string.downloads_qualityData), settings.downloadQuality == "data", { prefs.update { it.copy(downloadQuality = "data") } })
            }
        }
        item("fetch") {
            PillButton(stringResource(R.string.downloads_fetch), { vm.fetch { toast(context.getString(it)) } }, padded, primary = true, enabled = vm.link.isNotBlank() && vm.searching == null)
        }
        item("where") { Text(stringResource(R.string.downloads_where), padded, color = Meis.palette.textMuted) }
        vm.searching?.let { item("searching") { Text(stringResource(it), padded, color = Meis.palette.text) } }
        if (vm.tracks.isNotEmpty()) {
            item("start") {
                PillButton(stringResource(R.string.downloads_start), { vm.download(); toast(added) }, padded, icon = Icons.Rounded.Download, primary = true)
            }
            itemsIndexed(vm.tracks, key = { i, _ -> "found$i" }) { _, t -> TrackRow(t, onClick = {}, onMore = {}, showDuration = true) }
        }
        if (queue.isNotEmpty()) {
            item("pause") {
                if (paused) PillButton(stringResource(R.string.downloads_resume), { manager.resume() }, padded, icon = Icons.Rounded.PlayArrow, primary = true)
                else PillButton(stringResource(R.string.downloads_stop), { manager.pause() }, padded, icon = Icons.Rounded.Pause)
            }
            items(queue, key = { "job${it.id}" }) { DownloadItem(it) }
        }
        if (vm.tracks.isEmpty() && queue.isEmpty() && vm.searching == null) {
            item("empty") { Text(stringResource(R.string.downloads_empty), padded, color = Meis.palette.textMuted) }
        }
    }
}
