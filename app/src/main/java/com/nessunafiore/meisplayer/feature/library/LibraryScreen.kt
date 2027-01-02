package com.nessunafiore.meisplayer.feature.library

import androidx.compose.runtime.snapshotFlow
import com.nessunafiore.meisplayer.data.pins.Pin
import com.nessunafiore.meisplayer.feature.pins.pinsViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.ActionSheet
import com.nessunafiore.meisplayer.core.ui.Chip
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.NameDialog
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.PullRefresh
import com.nessunafiore.meisplayer.core.ui.SheetAction
import com.nessunafiore.meisplayer.core.ui.TrackRow
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.data.library.SortMode
import com.nessunafiore.meisplayer.data.library.sortedBy
import com.nessunafiore.meisplayer.feature.player.TrackMenu
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Lo que tapa el botón flotante: la última fila tiene que poder subir por encima. */
private val FabSpace = 88.dp
/** Al desplazarse deprisa no se piden las fotos de los artistas que solo pasan. */
private const val SETTLE_MS = 300L
/** Lo que ocupan Local y YouTube, con el hueco del botón flotante. */
private val FreshTaken = 260.dp

/**
 * Biblioteca: una sola lista con playlists, álbumes y artistas, del teléfono y en línea; primero lo fijado. Los filtros solo
 * se aplican al tocarlos; buscar, crear y cambiar la vista están en el encabezado.
 */
@Composable
fun LibraryScreen(nav: NavState) {
    val state = libraryState()
    val library = libraryViewModel()
    val player = playerViewModel()
    val prefs = settingsViewModel()
    val accountLists = playlistsViewModel()
    val actions = listActions()
    val entries = rememberLibraryEntries(nav)
    val scope = rememberCoroutineScope()
    val content by library.content.collectAsState()
    val scanning by library.scanning.collectAsState()
    val lists by library.playlists.collectAsState()
    val pins by pinsViewModel().items.collectAsState()
    val settings by prefs.state.collectAsState()
    val account by accountLists.account.collectAsState()
    val remote by accountLists.remote.collectAsState()
    val offline by accountLists.offline.collectAsState()
    val ui by player.ui.collectAsState()
    val favorites by player.favorites.collectAsState()
    val access = rememberAudioAccess(library::rescan)
    var songMenu by remember { mutableStateOf<Track?>(null) }
    var listMenu by remember { mutableStateOf<ListSource?>(null) }
    var sorting by remember { mutableStateOf(false) }
    var showExcluded by remember { mutableStateOf(false) }

    val filter = state.filter
    val asGrid = settings.libraryGrid
    val mode = SortMode.fromKey(settings.sort)
    val songs = remember(content.all, mode, filter) { if (filter == LibraryFilter.SONGS) content.all.sortedBy(mode) else emptyList() }
    val excluded = remember(settings.excludedFolders) { settings.excludedFolders.sorted() }

    LaunchedEffect(Unit) { accountLists.loadOffline() }
    LaunchedEffect(filter, account.connected, account.profile?.id) { if (filter == LibraryFilter.PLAYLISTS) accountLists.loadRemote() }

    val order = remember { NameOrder() }
    val everything = remember(content, lists, pins, offline, entries) {
        arrange(
            listOf(entries.of(AutoList.LOCAL, content.local), entries.of(AutoList.YOUTUBE, content.online)) + pins.mapNotNull { entries.of(it, lists, content) },
            lists.map(entries::of) + content.albums.map { entries.of(GroupKind.ALBUM, it) } + content.artists.map { entries.of(GroupKind.ARTIST, it) } +
                (if (offline.isEmpty()) emptyList() else listOf(entries.of(AutoList.OFFLINE, offline))),
            order,
        )
    }
    val shown = remember(everything, filter, remote, account.connected) {
        when (filter) {
            null -> everything
            LibraryFilter.SONGS -> emptyList()
            LibraryFilter.ALBUMS -> everything.filter { it.type == EntryType.ALBUM }
            LibraryFilter.ARTISTS -> everything.filter { it.type == EntryType.ARTIST }
            LibraryFilter.DEVICE -> everything.filter { (it.source as? ListSource.Auto)?.kind == AutoList.LOCAL } + content.folders.map { entries.of(GroupKind.FOLDER, it) }
            LibraryFilter.PLAYLISTS -> {
                // Las de la cuenta que ya están, fijadas o guardadas, no se repiten.
                val known = pins.mapTo(HashSet()) { it.ref } + lists.mapNotNull { list -> list.source?.let { Pin.YOUTUBE + it } }
                val cards = (remote as? Load.Done)?.data.orEmpty().filter { account.connected && Pin.YOUTUBE + it.browseId !in known }
                everything.filter { it.type == EntryType.PLAYLIST } + cards.mapIndexed { i, card -> entries.of(card, i) }
            }
        }
    }
    val names = remember(shown) { shown.filter { it.round }.associate { it.key to it.title } }
    LaunchedEffect(names) {
        if (names.isEmpty()) return@LaunchedEffect
        snapshotFlow { state.grid.layoutInfo.visibleItemsInfo.mapNotNull { names[it.key] } }.distinctUntilChanged()
            .collectLatest { seen -> delay(SETTLE_MS); library.loadPhotos(seen) }
    }

    val show: (LibraryFilter?) -> Unit = { next -> state.filter = next; scope.launch { state.grid.scrollToItem(0) } }
    /** Sin nada propio todavía: solo las playlists que lleva la app. */
    val fresh = filter == null && shown.all { it.source is ListSource.Auto }
    /** El filtro no tiene nada que mostrar. */
    val bare = when (filter) {
        null, LibraryFilter.PLAYLISTS -> false
        LibraryFilter.SONGS -> songs.isEmpty()
        LibraryFilter.DEVICE -> content.local.isEmpty() && (excluded.isEmpty() || !access.granted)
        else -> shown.isEmpty()
    }
    val notice: @Composable () -> Unit = {
        when {
            !access.granted -> AudioPermissionPanel(access.request)
            scanning -> LoadingState(Modifier.padding(Space.s6))
            else -> EmptyState(stringResource(R.string.state_emptyTitle), stringResource(if (filter == LibraryFilter.DEVICE) R.string.library_empty else R.string.library_nothing), Modifier)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Filters(filter) { show(if (it == filter) null else it) }
            PullRefresh(
                onRefresh = {
                    if (access.granted) { library.rescan(); delay(500) }
                    if (filter == LibraryFilter.PLAYLISTS) accountLists.loadRemote(force = true)
                },
                modifier = Modifier.weight(1f),
            ) {
                if (!content.ready) LoadingState()
                else BoxWithConstraints(Modifier.fillMaxSize()) {
                    val room = maxHeight
                    // El aviso queda centrado en lo que dejan las playlists y, si no cabe (en horizontal, con letra grande), se desplaza.
                    if (bare) Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = room), Arrangement.Center, Alignment.CenterHorizontally) { notice() }
                    else LazyVerticalGrid(
                        GridCells.Adaptive(100.dp), Modifier.fillMaxSize(), state.grid,
                        // Las canciones ya traen su propio margen.
                        contentPadding = if (filter == LibraryFilter.SONGS) PaddingValues(bottom = FabSpace) else PaddingValues(start = Space.s4, end = Space.s4, bottom = FabSpace),
                        horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalArrangement = Arrangement.spacedBy(if (asGrid && filter != LibraryFilter.SONGS) Space.s4 else 0.dp),
                    ) {
                        if (filter == LibraryFilter.SONGS) {
                            full("songs") { SongsHeader(songs.size, { sorting = true }) { player.playTracks(songs) } }
                            itemsIndexed(songs, key = { _, t -> t.id }, span = { _, _ -> GridItemSpan(maxLineSpan) }, contentType = { _, _ -> "song" }) { i, t ->
                                TrackRow(t, { player.playTracks(songs, i) }, { songMenu = t }, current = ui.current?.id == t.id, favorite = t.id in favorites, onFavorite = { player.toggleFavorite(t) })
                            }
                            return@LazyVerticalGrid
                        }
                        if (!access.granted && !fresh && filter == null) full("permission") { AudioPermissionRow(access.request) }
                        entries(shown, asGrid, actions::play) { listMenu = it }
                        if (fresh) full("fresh") { Box(Modifier.fillMaxWidth().heightIn(min = (room - FreshTaken).coerceAtLeast(0.dp)), Alignment.Center) { notice() } }
                        if (filter == LibraryFilter.PLAYLISTS && account.connected) when (remote) {
                            Load.Loading -> full("account") { LoadingState(Modifier.fillMaxWidth().padding(Space.s6)) }
                            Load.Failed -> full("account") { Box(Modifier.fillMaxWidth().padding(Space.s4), Alignment.Center) { PillButton(stringResource(R.string.state_retry), { accountLists.loadRemote(force = true) }) } }
                            is Load.Done -> Unit
                        }
                        if (filter == LibraryFilter.DEVICE && excluded.isNotEmpty()) full("excluded") {
                            Box(Modifier.fillMaxWidth().padding(top = Space.s2), contentAlignment = Alignment.Center) {
                                PillButton(stringResource(R.string.library_excludedFolders, excluded.size), { showExcluded = true }, icon = Icons.Rounded.FolderOff)
                            }
                        }
                    }
                }
            }
        }
        ShuffleButton(content.all.isNotEmpty(), state, Modifier.align(Alignment.BottomEnd).padding(Space.s4)) { player.playTracks(content.all, shuffle = true) }
    }

    songMenu?.let { TrackMenu(it, { songMenu = null }) }
    listMenu?.let { ListMenu(it, inLibrary = true) { listMenu = null } }
    if (sorting) SortSheet { sorting = false }
    if (showExcluded) ActionSheet(
        stringResource(R.string.library_excludedTitle), null,
        excluded.map { path ->
            val label = path.trimEnd('/').substringAfterLast('/').ifBlank { path }
            SheetAction(Icons.Rounded.Restore, "${stringResource(R.string.library_restoreFolder)}: $label") { prefs.update { it.copy(excludedFolders = it.excludedFolders - path) } }
        },
        { showExcluded = false },
    )
    if (state.creating) NameDialog(stringResource(R.string.playlists_create), onConfirm = { accountLists.create(it); state.creating = false }, onDismiss = { state.creating = false })
}

/** Tocar el filtro activo lo quita. */
@Composable
private fun Filters(active: LibraryFilter?, onPick: (LibraryFilter) -> Unit) {
    LazyRow(
        Modifier.padding(bottom = Space.s3), contentPadding = PaddingValues(horizontal = Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        items(LibraryFilter.entries) { f ->
            val on = f == active
            Chip(
                stringResource(f.label), on, { onPick(f) },
                leading = if (on) ({ Icon(Icons.Rounded.Close, stringResource(R.string.search_clear), tint = Meis.palette.onAccent, modifier = Modifier.size(16.dp)) }) else null,
            )
        }
    }
}

@Composable
private fun SongsHeader(count: Int, onSort: () -> Unit, onPlay: () -> Unit) {
    val p = Meis.palette
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.s4), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.library_tracks, count), color = p.textMuted, modifier = Modifier.weight(1f))
        IconBtn(Icons.Rounded.SwapVert, stringResource(R.string.library_sort), onSort, size = 44.dp)
        IconBtn(Icons.Rounded.PlayArrow, stringResource(R.string.library_playAll), onPlay, tint = p.accent, size = 44.dp, iconSize = 26.dp)
    }
}

/** Todo lo de la biblioteca en aleatorio. Arriba lleva su nombre; al bajar queda solo el icono. */
@Composable
private fun ShuffleButton(visible: Boolean, state: LibraryState, modifier: Modifier, onClick: () -> Unit) {
    val p = Meis.palette
    val top by remember(state) { derivedStateOf { !state.grid.canScrollBackward } }
    val label = stringResource(R.string.library_shuffleEverything)
    AnimatedVisibility(visible, modifier, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
        ExtendedFloatingActionButton(
            text = { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1) },
            // Con el texto a la vista, leerlo dos veces sobra.
            icon = { Icon(Icons.Rounded.Shuffle, if (top) null else label) },
            onClick = onClick, expanded = top, shape = Radius.full, containerColor = p.accent, contentColor = p.onAccent,
        )
    }
}

private fun LazyGridScope.full(key: String, content: @Composable () -> Unit) = item(key, span = { GridItemSpan(maxLineSpan) }, contentType = "full") { content() }

private fun LazyGridScope.entries(list: List<LibraryEntry>, asGrid: Boolean, onPlay: (ListSource) -> Unit, onMenu: (ListSource) -> Unit) {
    if (asGrid) items(list, key = { it.key }, contentType = { "card" }) { EntryCard(it, onPlay, onMenu) }
    else items(list, key = { it.key }, span = { GridItemSpan(maxLineSpan) }, contentType = { "row" }) { EntryRow(it, onMenu = onMenu) }
}
