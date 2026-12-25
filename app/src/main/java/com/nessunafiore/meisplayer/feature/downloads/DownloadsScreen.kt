package com.nessunafiore.meisplayer.feature.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Chip
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.data.db.DownloadStatus

private enum class DlTab { LINK, QUEUE, HISTORY }

/** Descargas: por enlace (YouTube / YouTube Music), cola en curso e historial. Los archivos van a Música/MeisPlayer. */
@Composable
fun DownloadsScreen() {
    val g = LocalGraph.current
    val rows by g.downloads.rows.collectAsState()
    var tab by rememberSaveable { mutableStateOf(DlTab.LINK) }
    val active = rows.count { it.status == DownloadStatus.PENDING || it.status == DownloadStatus.RUNNING }
    Column(Modifier.fillMaxSize()) {
        PageTitle(stringResource(R.string.nav_downloads))
        Row(Modifier.padding(horizontal = Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            Chip(stringResource(R.string.downloads_url), tab == DlTab.LINK, { tab = DlTab.LINK })
            Chip(stringResource(R.string.downloads_queue) + if (active > 0) " ($active)" else "", tab == DlTab.QUEUE, { tab = DlTab.QUEUE })
            Chip(stringResource(R.string.downloads_history), tab == DlTab.HISTORY, { tab = DlTab.HISTORY })
        }
        Column(Modifier.fillMaxWidth().padding(top = Space.s3)) {
            when (tab) {
                DlTab.LINK -> LinkTab(onAdded = { tab = DlTab.QUEUE })
                DlTab.QUEUE -> DownloadList(history = false)
                DlTab.HISTORY -> DownloadList(history = true)
            }
        }
    }
}
