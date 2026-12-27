package com.nessunafiore.meisplayer.feature.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Chip
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.TrackRow
import com.nessunafiore.meisplayer.core.ui.graphViewModel

/** Pegar un enlace, ver las canciones con su portada y añadirlas a la cola de descargas. */
@Composable
fun LinkTab(onAdded: () -> Unit) {
    val g = LocalGraph.current
    val toast = LocalToast.current
    val settings by g.settings.state.collectAsState()
    val vm = graphViewModel { LinkViewModel(yt, downloads, spotifyImporter) }
    val invalid = stringResource(R.string.downloads_linkHint)
    val spotifyMsg = stringResource(R.string.downloads_spotifyLink)
    val fail = stringResource(R.string.state_errorText)
    val added = stringResource(R.string.toast_downloadAdded)

    Column(Modifier.fillMaxSize().padding(horizontal = Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        OutlinedTextField(vm.link, { vm.link = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(stringResource(R.string.downloads_linkHint)) })
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            Chip(stringResource(R.string.downloads_qualityBest), settings.downloadQuality == "best", { g.settings.update { it.copy(downloadQuality = "best") } })
            Chip(stringResource(R.string.downloads_qualityData), settings.downloadQuality == "data", { g.settings.update { it.copy(downloadQuality = "data") } })
        }
        PillButton(stringResource(R.string.downloads_fetch), {
            vm.fetch { problem ->
                toast(when (problem) {
                    LinkViewModel.Problem.INVALID -> invalid
                    LinkViewModel.Problem.SPOTIFY -> spotifyMsg
                    LinkViewModel.Problem.FAILED -> fail
                })
            }
        }, primary = true, enabled = vm.link.isNotBlank() && !vm.loading)
        Text(stringResource(R.string.downloads_where), color = Meis.palette.textMuted)
        when {
            vm.loading -> LoadingState(Modifier.fillMaxWidth().padding(Space.s6))
            vm.tracks.isEmpty() -> Text(stringResource(R.string.downloads_empty), color = Meis.palette.textMuted)
            else -> {
                PillButton(stringResource(R.string.downloads_add), { vm.download(); toast(added); onAdded() }, icon = Icons.Rounded.Download, primary = true)
                LazyColumn(Modifier.fillMaxSize()) { items(vm.tracks, key = { it.id }) { t -> TrackRow(t, onClick = {}, onMore = {}, showDuration = true) } }
            }
        }
    }
}
