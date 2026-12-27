package com.nessunafiore.meisplayer.feature.spotify

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.GridCard
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.feature.settings.FlowChips
import com.nessunafiore.meisplayer.spotify.SpotifyPlaylist
import com.nessunafiore.meisplayer.spotify.SpotifyState

/** Listas de Spotify en cuadrícula, como en el escritorio: tocar una la copia a "Guardadas". */
@Composable
fun SpotifyScreen() {
    val vm = graphViewModel { SpotifyViewModel(spotifyAuth, spotifyApi, spotifyImporter, scope) }
    val toast = LocalToast.current
    val context = LocalContext.current
    val state by vm.connection.collectAsState()
    val progress by vm.progress.collectAsState()
    val lists by vm.lists.collectAsState()
    val failed = stringResource(R.string.spotify_failed)
    LaunchedEffect(state) { vm.loadLists() }
    val bring: (SpotifyPlaylist) -> Unit = { list ->
        vm.import(list) { r -> toast(if (r == null) failed else context.getString(R.string.spotify_imported, r.first.toString(), r.second.toString())) }
    }

    Column(Modifier.fillMaxSize()) {
        PageTitle(stringResource(R.string.spotify_title))
        if (state != SpotifyState.CONNECTED) { Text(stringResource(R.string.spotify_needKeys), color = Meis.palette.textMuted, modifier = Modifier.padding(Space.s4)); return@Column }
        progress?.let { SpotifyProgress(it, Modifier.padding(horizontal = Space.s4)) }
        when (val found = lists) {
            Load.Loading -> LoadingState()
            Load.Failed -> Column(Modifier.padding(Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s3)) {
                Text(failed, color = Meis.palette.danger)
                FlowChips {
                    PillButton(stringResource(R.string.state_retry), vm::loadLists, primary = true)
                    PillButton(stringResource(R.string.spotify_forget), { vm.forget() })
                }
            }
            is Load.Done -> {
                Text(stringResource(R.string.spotify_hint), color = Meis.palette.textMuted, modifier = Modifier.padding(horizontal = Space.s4))
                LazyVerticalGrid(
                    GridCells.Adaptive(140.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(Space.s4),
                    horizontalArrangement = Arrangement.spacedBy(Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s4),
                ) {
                    items(found.data, key = { it.id }) { l ->
                        GridCard(l.name, stringResource(R.string.playlists_count, l.total.toString()), l.cover, { bring(l) }, enabled = progress == null)
                    }
                }
            }
        }
    }
}
