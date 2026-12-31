package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Tab
import com.nessunafiore.meisplayer.feature.spotify.SpotifyProgress
import com.nessunafiore.meisplayer.feature.spotify.SpotifyViewModel
import com.nessunafiore.meisplayer.feature.spotify.text
import com.nessunafiore.meisplayer.spotify.SpotifyPlaylist
import com.nessunafiore.meisplayer.spotify.SpotifyPublic
import com.nessunafiore.meisplayer.spotify.SpotifyState

/** Cómo se leen las listas de Spotify, como en PC: por enlace, sin claves, o con la API y tu cuenta. */
@Composable
fun SpotifySection(nav: NavState) {
    val prefs = settingsViewModel()
    val vm = graphViewModel { SpotifyViewModel(spotifyAuth, spotifyApi, spotifyImporter, scope, library) }
    val state by vm.connection.collectAsState()
    val progress by vm.progress.collectAsState()
    val settings by prefs.state.collectAsState()
    // Quien ya tenía sus claves sigue viéndolas.
    val api = settings.spotifyApi ?: (state != SpotifyState.NO_KEYS)
    LaunchedEffect(api, state) { if (api && state == SpotifyState.CONNECTED) vm.loadLists() }
    SurfaceCard {
        Text("Spotify", style = MaterialTheme.typography.titleLarge, color = Meis.palette.text)
        ModeSelector(api) { on -> prefs.update { it.copy(spotifyApi = on) } }
        Text(stringResource(if (api) R.string.spotify_apiHint else R.string.spotify_publicHint), color = Meis.palette.textMuted)
        progress?.let { SpotifyProgress(it) }
        AnimatedVisibility(!api) { PublicLink(vm, progress != null) }
        AnimatedVisibility(api) {
            if (state == SpotifyState.CONNECTED) ConnectedLists(vm, nav) { prefs.update { it.copy(spotifyApi = false) } }
            else Keys(vm, state)
        }
    }
}

@Composable
private fun ConnectedLists(vm: SpotifyViewModel, nav: NavState, onUsePublic: () -> Unit) {
    val toast = LocalToast.current
    val context = LocalContext.current
    val lists by vm.lists.collectAsState()
    val saved by vm.saved.collectAsState()
    val progress by vm.progress.collectAsState()
    val busyId by vm.busyId.collectAsState()
    val queuedIds by vm.queuedIds.collectAsState()
    val busy = progress != null || busyId != null
    val savedBySource = saved.mapNotNull { p -> p.source?.let { it to p } }.toMap()
    val onImport: (List<SpotifyPlaylist>) -> Unit = { batch ->
        vm.importBatch(batch) { r, problem ->
            toast(r?.text(context) ?: context.getString(problem.text()))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        Text(stringResource(R.string.spotify_connected), color = Meis.palette.success)
        when (val found = lists) {
            Load.Loading -> LoadingState(Modifier.fillMaxWidth().padding(Space.s3))
            Load.Failed -> Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
                Text(stringResource(vm.problem.text()), color = Meis.palette.danger)
                FlowChips {
                    PillButton(stringResource(R.string.spotify_usePublic), onUsePublic, primary = true)
                    PillButton(stringResource(R.string.state_retry), vm::loadLists)
                    PillButton(stringResource(R.string.spotify_disconnect), { vm.forget() })
                }
            }
            is Load.Done -> {
                val all = found.data
                val pending = all.filter { !savedBySource.containsKey(SpotifyPublic.listId(it.id)) }
                val importedCount = all.size - pending.size
                var expanded by remember { mutableStateOf(false) }
                val p = Meis.palette
                if (all.isNotEmpty()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(Radius.md)
                            .background(p.surface)
                            .border(1.dp, p.border, Radius.md),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { expanded = !expanded }
                                .padding(horizontal = Space.s3, vertical = Space.s3),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.spotify_title), color = p.text, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(R.string.spotify_importedCount, importedCount.toString(), all.size.toString()),
                                    color = p.textMuted,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = p.textMuted)
                        }
                        AnimatedVisibility(expanded) {
                            Column(
                                Modifier.fillMaxWidth().padding(start = Space.s3, end = Space.s3, bottom = Space.s3),
                                verticalArrangement = Arrangement.spacedBy(Space.s2),
                            ) {
                                FlowChips {
                                    if (pending.isNotEmpty()) {
                                        PillButton(stringResource(R.string.spotify_importAll), { onImport(pending) }, icon = Icons.Rounded.Download, primary = true, enabled = !busy)
                                    }
                                    if (importedCount > 0) {
                                        PillButton(stringResource(R.string.spotify_seeLists), { nav.select(Tab.LIBRARY) }, icon = Icons.Rounded.QueueMusic)
                                    }
                                }
                                Column(
                                    Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(Space.s2),
                                ) {
                                    for (list in all) {
                                        val existing = savedBySource[SpotifyPublic.listId(list.id)]
                                        val active = busyId == list.id
                                        val queued = list.id in queuedIds
                                        SpotifyPlaylistRow(
                                            list = list,
                                            count = existing?.count ?: list.total,
                                            imported = existing != null,
                                            active = active,
                                            queued = queued,
                                            busy = busy,
                                            progressText = if (active && progress != null) "${progress!!.done}/${progress!!.total}" else null,
                                            onImport = { onImport(listOf(list)) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                FlowChips {
                    PillButton(stringResource(R.string.spotify_disconnect), { vm.forget() })
                }
            }
        }
    }
}

@Composable
private fun SpotifyPlaylistRow(
    list: SpotifyPlaylist,
    count: Int,
    imported: Boolean,
    active: Boolean,
    queued: Boolean,
    busy: Boolean,
    progressText: String?,
    onImport: () -> Unit,
) {
    val p = Meis.palette
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Radius.md)
            .background(if (active) p.surfaceRaised else p.surface)
            .border(1.dp, if (active) p.accent else p.border, Radius.md)
            .padding(horizontal = Space.s3, vertical = Space.s2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.s3),
    ) {
        Cover(list.cover, 42.dp, shape = Radius.sm)
        Column(Modifier.weight(1f)) {
            Text(list.name, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.playlists_count, count.toString()), color = p.textMuted, style = MaterialTheme.typography.bodySmall)
        }
        when {
            active -> Text(progressText ?: "…", color = p.accent, style = MaterialTheme.typography.labelMedium)
            queued -> Text(stringResource(R.string.spotify_queued), color = p.textMuted, style = MaterialTheme.typography.labelMedium)
            imported -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s1)) {
                Icon(Icons.Rounded.Check, null, tint = p.success, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.spotify_ready), color = p.success, style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = onImport, enabled = !busy, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Refresh, stringResource(R.string.explore_refresh), tint = p.textMuted, modifier = Modifier.size(18.dp))
                }
            }
            else -> PillButton(stringResource(R.string.playlists_import), onImport, enabled = !busy)
        }
    }
}

@Composable
private fun ModeSelector(api: Boolean, onChange: (Boolean) -> Unit) {
    val p = Meis.palette
    var open by remember { mutableStateOf(false) }
    val label: @Composable (Boolean) -> String = { stringResource(if (it) R.string.spotify_api else R.string.spotify_public) }
    Box {
        Row(
            Modifier.fillMaxWidth().clip(Radius.md).background(p.surfaceRaised).border(1.dp, p.border, Radius.md).clickable { open = true }.padding(horizontal = Space.s4, vertical = Space.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${stringResource(R.string.spotify_mode)}: ${label(api)}", color = p.text, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ExpandMore, null, tint = p.textMuted)
        }
        DropdownMenu(open, { open = false }, Modifier.background(p.surfaceRaised)) {
            for (option in listOf(false, true)) DropdownMenuItem({ Text(label(option), color = if (option == api) p.accent else p.text) }, { open = false; if (option != api) onChange(option) })
        }
    }
}

/** Sin claves: se pega el enlace de una lista pública. */
@Composable
private fun PublicLink(vm: SpotifyViewModel, busy: Boolean) {
    val toast = LocalToast.current
    val context = LocalContext.current
    var link by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        Notice(R.string.spotify_limit)
        OutlinedTextField(link, { link = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.spotify_link)) })
        PillButton(stringResource(R.string.playlists_import), {
            vm.import(link) { r, problem ->
                if (r != null) link = ""
                toast(r?.text(context) ?: context.getString(problem.text()))
            }
        }, icon = Icons.Rounded.PlaylistAdd, primary = true, enabled = !busy && link.isNotBlank())
    }
}

/** Lo que conviene saber antes de empezar. */
@Composable
private fun Notice(text: Int) {
    val p = Meis.palette
    Text(
        stringResource(text), color = p.text,
        modifier = Modifier.fillMaxWidth().clip(Radius.md).background(p.surfaceRaised).border(1.dp, p.accent, Radius.md).padding(horizontal = Space.s4, vertical = Space.s3),
    )
}

/** Client ID propio (cifrado) y permiso en el navegador, en un solo paso. */
@Composable
private fun Keys(vm: SpotifyViewModel, state: SpotifyState) {
    val toast = LocalToast.current
    val failed = stringResource(R.string.spotify_connectFailed)
    val saved = state == SpotifyState.KEYS_SAVED
    var clientId by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        Notice(R.string.spotify_premium)
        if (saved) Text(stringResource(R.string.spotify_keysSaved), color = Meis.palette.textMuted)
        else OutlinedTextField(
            clientId, { clientId = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.spotify_clientId)) },
            visualTransformation = PasswordVisualTransformation(),
        )
        FlowChips {
            PillButton(
                stringResource(if (saved) R.string.spotify_connect else R.string.spotify_saveKeys),
                { if (vm.connect(clientId)) clientId = "" else toast(failed) }, primary = true, enabled = saved || clientId.isNotBlank(),
            )
            if (saved) PillButton(stringResource(R.string.spotify_disconnect), { vm.forget() })
        }
        SpotifyGuide()
    }
}
