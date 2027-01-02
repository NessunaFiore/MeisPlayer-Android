package com.nessunafiore.meisplayer.feature.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Favorite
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
import androidx.compose.ui.draw.clip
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
import com.nessunafiore.meisplayer.data.db.MeisDb
import com.nessunafiore.meisplayer.data.library.SortMode
import com.nessunafiore.meisplayer.data.library.sortedBy
import com.nessunafiore.meisplayer.feature.player.TrackMenu
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Lo que se ve de cada clase sin filtrar; el resto, con «Ver todo». */
private const val PREVIEW_GRID = 6
private const val PREVIEW_LIST = 4
/** Lo que tapa el botón flotante: la última fila tiene que poder subir por encima. */
private val FabSpace = 88.dp

/**
 * Biblioteca en una sola pantalla: las playlists que lleva la app, las del usuario, álbumes y artistas, del teléfono y en
 * línea. Los filtros dejan solo una parte; buscar, crear y cambiar la vista están en el encabezado.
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
    val preview = if (asGrid) PREVIEW_GRID else PREVIEW_LIST
    val albumLists = remember(lists) { lists.filter { it.isAlbum } }
    val (spotifyLists, ownLists) = remember(lists) { lists.filter { !it.isAlbum && !it.isFavorites }.partition { it.isSpotify } }
    val mode = SortMode.fromKey(settings.sort)
    val songs = remember(content.all, mode, filter) { if (filter == LibraryFilter.SONGS) content.all.sortedBy(mode) else emptyList() }
    val excluded = remember(settings.excludedFolders) { settings.excludedFolders.sorted() }

    LaunchedEffect(Unit) { accountLists.loadOffline() }
    LaunchedEffect(filter, account.connected, account.profile?.id) { if (filter == LibraryFilter.PLAYLISTS) accountLists.loadRemote() }
    val shownArtists = when (filter) {
        LibraryFilter.ARTISTS -> content.artists
        null -> content.artists.take(preview)
        else -> emptyList()
    }
    LaunchedEffect(shownArtists) { library.loadPhotos(shownArtists.map { it.title }) }

    val show: (LibraryFilter?) -> Unit = { next -> state.filter = next; scope.launch { state.grid.scrollToItem(0) } }
    val favoritesName = stringResource(R.string.playlists_favorites)
    val tiles = buildList {
        add(AutoTile(AutoList.LOCAL.icon, stringResource(AutoList.LOCAL.label), content.local.size) { nav.push(Route.Auto(AutoList.LOCAL)) })
        add(AutoTile(AutoList.YOUTUBE.icon, stringResource(AutoList.YOUTUBE.label), content.online.size) { nav.push(Route.Auto(AutoList.YOUTUBE)) })
        add(AutoTile(Icons.Rounded.Favorite, favoritesName, lists.firstOrNull { it.isFavorites }?.count ?: 0, { listMenu = ListSource.Saved(MeisDb.FAVORITES_ID, favoritesName) }) {
            nav.push(Route.PlaylistDetail(MeisDb.FAVORITES_ID, favoritesName))
        })
        if (offline.isNotEmpty()) add(AutoTile(Icons.Rounded.CloudDone, stringResource(AutoList.OFFLINE.label), offline.size) { nav.push(Route.Auto(AutoList.OFFLINE)) })
    }
    /** Nada que mostrar en esta vista; las playlists siempre tienen las de la app. */
    val bare = when (filter) {
        null -> ownLists.isEmpty() && spotifyLists.isEmpty() && albumLists.isEmpty() && content.albums.isEmpty() && content.artists.isEmpty()
        LibraryFilter.SONGS -> content.all.isEmpty()
        LibraryFilter.ALBUMS -> albumLists.isEmpty() && content.albums.isEmpty()
        LibraryFilter.ARTISTS -> content.artists.isEmpty()
        LibraryFilter.DEVICE -> content.local.isEmpty() && (excluded.isEmpty() || !access.granted)
        LibraryFilter.PLAYLISTS -> false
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
                when {
                    !content.ready -> LoadingState()
                    // El aviso queda centrado en lo que dejan las tarjetas y, si no cabe (en horizontal, con letra grande), se desplaza.
                    bare -> BoxWithConstraints(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight), verticalArrangement = Arrangement.SpaceBetween) {
                            Box(Modifier.fillMaxWidth()) { if (filter == null) AutoTiles(tiles, Modifier.padding(horizontal = Space.s4)) }
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                when {
                                    !access.granted -> AudioPermissionPanel(access.request)
                                    scanning -> LoadingState()
                                    else -> EmptyState(stringResource(R.string.state_emptyTitle), stringResource(if (filter == LibraryFilter.DEVICE) R.string.library_empty else R.string.library_nothing))
                                }
                            }
                            Spacer(Modifier)
                        }
                    }
                    else -> LazyVerticalGrid(
                        GridCells.Adaptive(100.dp), Modifier.fillMaxSize(), state.grid,
                        // Las canciones ya traen su propio margen.
                        contentPadding = if (filter == LibraryFilter.SONGS) PaddingValues(bottom = FabSpace) else PaddingValues(start = Space.s4, end = Space.s4, bottom = FabSpace),
                        horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalArrangement = Arrangement.spacedBy(if (asGrid && filter != LibraryFilter.SONGS) Space.s3 else 0.dp),
                    ) {
                        fun section(title: Int, all: List<LibraryEntry>, goTo: LibraryFilter) {
                            if (all.isEmpty()) return
                            full("title:$goTo") { Heading(stringResource(title), if (all.size > preview) ({ show(goTo) }) else null) }
                            entries(all.take(preview), asGrid, actions::play) { listMenu = it }
                        }
                        when (filter) {
                            null -> {
                                full("auto") { AutoTiles(tiles) }
                                if (!access.granted) full("permission") { AudioPermissionPanel(access.request) }
                                section(R.string.library_playlists, (ownLists + spotifyLists).map(entries::of), LibraryFilter.PLAYLISTS)
                                section(R.string.library_albums, albumLists.map(entries::of) + content.albums.map { entries.of(GroupKind.ALBUM, it) }, LibraryFilter.ALBUMS)
                                section(R.string.library_artists, content.artists.map { entries.of(GroupKind.ARTIST, it) }, LibraryFilter.ARTISTS)
                            }
                            LibraryFilter.SONGS -> {
                                full("songs") { SongsHeader(songs.size, { sorting = true }) { player.playTracks(songs) } }
                                itemsIndexed(songs, key = { _, t -> t.id }, span = { _, _ -> GridItemSpan(maxLineSpan) }, contentType = { _, _ -> "song" }) { i, t ->
                                    TrackRow(t, { player.playTracks(songs, i) }, { songMenu = t }, current = ui.current?.id == t.id, favorite = t.id in favorites, onFavorite = { player.toggleFavorite(t) })
                                }
                            }
                            LibraryFilter.ALBUMS -> entries(albumLists.map(entries::of) + content.albums.map { entries.of(GroupKind.ALBUM, it) }, asGrid, actions::play) { listMenu = it }
                            LibraryFilter.ARTISTS -> entries(content.artists.map { entries.of(GroupKind.ARTIST, it) }, asGrid, actions::play) { listMenu = it }
                            LibraryFilter.PLAYLISTS -> {
                                full("auto") { AutoTiles(tiles) }
                                full("title:own") { Heading(stringResource(R.string.playlists_saved)) }
                                if (ownLists.isEmpty()) full("none:own") { Text(stringResource(R.string.playlists_none), color = Meis.palette.textMuted) }
                                entries(ownLists.map(entries::of), asGrid, actions::play) { listMenu = it }
                                if (spotifyLists.isNotEmpty()) full("title:spotify") { Heading(stringResource(R.string.spotify_title)) }
                                entries(spotifyLists.map(entries::of), asGrid, actions::play) { listMenu = it }
                                if (account.connected) {
                                    full("title:account") { Heading(stringResource(R.string.playlists_account)) }
                                    when (val found = remote) {
                                        Load.Loading -> full("account") { LoadingState(Modifier.fillMaxWidth().padding(Space.s6)) }
                                        Load.Failed -> full("account") { Row { PillButton(stringResource(R.string.state_retry), { accountLists.loadRemote(force = true) }) } }
                                        is Load.Done -> {
                                            if (found.data.isEmpty()) full("account") { Text(stringResource(R.string.playlists_none), color = Meis.palette.textMuted) }
                                            entries(found.data.mapIndexed { i, card -> entries.of(card, i) }, asGrid, actions::play) { listMenu = it }
                                        }
                                    }
                                }
                            }
                            LibraryFilter.DEVICE -> {
                                full("auto") { AutoTiles(tiles.take(1)) }
                                full("title:folders") { Heading(stringResource(R.string.library_folderNames)) }
                                entries(content.folders.map { entries.of(GroupKind.FOLDER, it) }, asGrid, actions::play) { listMenu = it }
                                if (excluded.isNotEmpty()) full("excluded") {
                                    Box(Modifier.fillMaxWidth().padding(top = Space.s2), contentAlignment = Alignment.Center) {
                                        PillButton(stringResource(R.string.library_excludedFolders, excluded.size), { showExcluded = true }, icon = Icons.Rounded.FolderOff)
                                    }
                                }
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
                leading = if (on) ({ Icon(Icons.Rounded.Close, stringResource(R.string.search_clear), tint = Meis.palette.onSelected, modifier = Modifier.size(16.dp)) }) else null,
            )
        }
    }
}

@Composable
private fun Heading(text: String, onAll: (() -> Unit)? = null) {
    val p = Meis.palette
    Row(Modifier.fillMaxWidth().padding(top = Space.s3), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = p.text, maxLines = 1, modifier = Modifier.weight(1f))
        if (onAll != null) Text(
            stringResource(R.string.library_seeAll), color = p.accent, style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clip(Radius.full).clickable(onClick = onAll).padding(horizontal = Space.s3, vertical = Space.s2),
        )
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
