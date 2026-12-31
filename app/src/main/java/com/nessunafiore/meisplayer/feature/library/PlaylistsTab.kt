package com.nessunafiore.meisplayer.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.GridCard
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.NameDialog
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route

/** Listas como en el escritorio: "Guardadas" y, con sesión, "De tu cuenta", en cuadrícula de portadas. */
@Composable
fun PlaylistsTab(nav: NavState) {
    val player = playerViewModel()
    val vm = graphViewModel { PlaylistsViewModel(library, account, yt, ::offlineCachedTracks) }
    val lists by vm.saved.collectAsState()
    val account by vm.account.collectAsState()
    val remote by vm.remote.collectAsState()
    val offline by vm.offline.collectAsState()
    val actions = listActions()
    var menu by remember { mutableStateOf<ListSource?>(null) }
    var creating by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.loadOffline() }
    LaunchedEffect(account.connected, account.profile?.id) { vm.loadRemote() }
    LazyVerticalGrid(
        GridCells.Adaptive(140.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Space.s4, end = Space.s4, bottom = Space.s6),
        horizontalArrangement = Arrangement.spacedBy(Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s4),
    ) {
        full {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.playlists_saved), style = MaterialTheme.typography.titleLarge, color = Meis.palette.text, modifier = Modifier.weight(1f))
                PillButton(stringResource(R.string.playlists_create), { creating = true }, icon = Icons.Rounded.Add, primary = true)
            }
        }
        if (offline.isNotEmpty()) {
            item(key = "offline_cache") {
                GridCard(
                    title = stringResource(R.string.playlists_offline),
                    subtitle = stringResource(R.string.playlists_count, offline.size.toString()),
                    cover = offline.firstOrNull()?.coverUrl,
                    onClick = { nav.push(Route.OfflineCache) },
                    badge = Icons.Rounded.CloudDone,
                    onPlay = { player.playTracks(offline) },
                )
            }
        }
        val regularLists = lists.filter { it.source?.startsWith("spotify:") != true }
        val spotifyLists = lists.filter { it.source?.startsWith("spotify:") == true }
        items(regularLists, key = { it.id }) { l ->
            val name = if (l.isFavorites) stringResource(R.string.playlists_favorites) else l.name
            GridCard(name, stringResource(R.string.playlists_count, l.count.toString()), l.cover, { nav.push(Route.PlaylistDetail(l.id, name)) }, badge = if (l.isFavorites) Icons.Rounded.Favorite else null,
                onLong = { menu = ListSource.Saved(l.id, name) }, onPlay = { actions.play(ListSource.Saved(l.id, name)) })
        }
        if (spotifyLists.isNotEmpty()) {
            full { Text(stringResource(R.string.spotify_title), style = MaterialTheme.typography.titleLarge, color = Meis.palette.text, modifier = Modifier.padding(top = Space.s3)) }
            items(spotifyLists, key = { it.id }) { l ->
                GridCard(
                    l.name,
                    stringResource(R.string.playlists_count, l.count.toString()),
                    l.cover,
                    { nav.push(Route.PlaylistDetail(l.id, l.name)) },
                    onLong = { menu = ListSource.Saved(l.id, l.name) },
                    onPlay = { actions.play(ListSource.Saved(l.id, l.name)) },
                )
            }
        }
        if (account.connected) {
            full { Text(stringResource(R.string.playlists_account), style = MaterialTheme.typography.titleLarge, color = Meis.palette.text, modifier = Modifier.padding(top = Space.s3)) }
            when (val found = remote) {
                Load.Loading -> full { LoadingState(Modifier.fillMaxWidth().padding(Space.s6)) }
                Load.Failed -> full { PillButton(stringResource(R.string.state_retry), vm::loadRemote) }
                is Load.Done -> {
                    if (found.data.isEmpty()) full { Text(stringResource(R.string.playlists_none), color = Meis.palette.textMuted) }
                    items(found.data, contentType = { "list" }) { c ->
                        val source = c.browseId?.let { ListSource.Remote(it, c.title) }
                        GridCard(c.title, c.subtitle, c.cover, { source?.let { nav.push(Route.Collection(it.browseId, c.title, inLibrary = true)) } }, onLong = source?.let { { menu = it } }, onPlay = source?.let { { actions.play(it) } })
                    }
                }
            }
        }
    }
    menu?.let { ListMenu(it, inLibrary = true) { menu = null } }
    if (creating) NameDialog(stringResource(R.string.playlists_create), onConfirm = { vm.create(it); creating = false }, onDismiss = { creating = false })
}

private fun LazyGridScope.full(content: @Composable () -> Unit) = item(span = { GridItemSpan(maxLineSpan) }) { content() }
