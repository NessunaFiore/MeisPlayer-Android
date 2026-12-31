package com.nessunafiore.meisplayer.feature.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shuffle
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.artists.of
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.ActionSheet
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SheetAction
import com.nessunafiore.meisplayer.data.library.Group
import com.nessunafiore.meisplayer.data.library.groupByAlbum
import com.nessunafiore.meisplayer.data.library.groupByArtist
import com.nessunafiore.meisplayer.data.library.groupByFolder
import com.nessunafiore.meisplayer.feature.explore.Hero
import com.nessunafiore.meisplayer.feature.player.TrackList
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel

enum class GroupKind { ALBUM, ARTIST, FOLDER }

/** Vista de detalle a pantalla completa para álbum, artista o carpeta (regresa con el gesto/botón Atrás). */
@Composable
fun GroupDetail(kind: GroupKind, group: Group) {
    val player = playerViewModel()
    val library = libraryViewModel()
    val photos by library.photos.collectAsState()
    var editing by remember(group.key) { mutableStateOf(false) }
    val heroPhoto = if (kind == GroupKind.ARTIST) photos.of(group.title) ?: group.cover else group.cover
    TrackList(group.tracks, Modifier.fillMaxSize(), header = {
        item { Hero(group.title, heroPhoto, round = kind == GroupKind.ARTIST) }
        item {
            Row(Modifier.padding(horizontal = Space.s4, vertical = Space.s2), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                PillButton(stringResource(R.string.player_play), { player.playTracks(group.tracks) }, icon = Icons.Rounded.PlayArrow, primary = true)
                PillButton(stringResource(R.string.library_shuffle), { player.playTracks(group.tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle)
                if (kind == GroupKind.ARTIST) PillButton(stringResource(R.string.artist_changePhoto), { editing = true }, icon = Icons.Rounded.PhotoCamera)
            }
        }
    })
    if (editing) ArtistPhotoDialog(group.title) { editing = false }
}

/** Álbumes, artistas o carpetas como cuadrícula de portadas; en Carpetas se pueden excluir y restaurar. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GroupsTab(kind: GroupKind, onOpen: (Group) -> Unit) {
    val library = libraryViewModel()
    val prefs = settingsViewModel()
    val allSongs by library.songs.collectAsState()
    val settings by prefs.state.collectAsState()
    var folderMenu by remember(kind) { mutableStateOf<Group?>(null) }
    var showExcluded by remember(kind) { mutableStateOf(false) }
    val songs = remember(allSongs, settings.excludedFolders) { allSongs.filter { it.folder !in settings.excludedFolders } }
    val groups = remember(songs, kind) {
        when (kind) { GroupKind.ALBUM -> songs.groupByAlbum(); GroupKind.ARTIST -> songs.groupByArtist(); GroupKind.FOLDER -> songs.groupByFolder() }
    }
    val photos by library.photos.collectAsState()
    if (kind == GroupKind.ARTIST) LaunchedEffect(groups) { library.loadPhotos(groups.map { it.title }) }
    val excluded = settings.excludedFolders.sorted()
    if (groups.isEmpty() && !(kind == GroupKind.FOLDER && excluded.isNotEmpty())) {
        EmptyState(stringResource(R.string.state_emptyTitle))
        return
    }
    LazyVerticalGrid(
        GridCells.Adaptive(140.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(Space.s4),
        horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalArrangement = Arrangement.spacedBy(Space.s4),
    ) {
        items(groups, key = { it.key }) { grp ->
            val artist = kind == GroupKind.ARTIST
            val folder = kind == GroupKind.FOLDER
            Column(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onOpen(grp) },
                        onLongClick = if (folder) ({ folderMenu = grp }) else null,
                    ),
                horizontalAlignment = if (artist) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                if (artist) {
                    Cover(photos.of(grp.title) ?: grp.cover, 132.dp, shape = Radius.full)
                } else {
                    Box(Modifier.fillMaxWidth()) {
                        Cover(grp.cover, 140.dp, Modifier.fillMaxWidth(), Radius.md)
                        if (folder) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(Space.s2)
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                IconBtn(Icons.Rounded.MoreVert, stringResource(R.string.player_more), { folderMenu = grp }, tint = Color.White, size = 32.dp, iconSize = 18.dp)
                            }
                        }
                    }
                }
                Ellipsis(grp.title, Modifier.padding(top = Space.s2), bold = true)
                Ellipsis(
                    when (kind) {
                        GroupKind.ARTIST, GroupKind.FOLDER -> stringResource(R.string.library_tracks, grp.tracks.size)
                        GroupKind.ALBUM -> grp.subtitle
                    },
                    color = Meis.palette.textMuted,
                )
            }
        }
        if (kind == GroupKind.FOLDER && excluded.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(top = Space.s2), contentAlignment = Alignment.Center) {
                    PillButton(
                        stringResource(R.string.library_excludedFolders, excluded.size),
                        { showExcluded = true },
                        icon = Icons.Rounded.FolderOff,
                    )
                }
            }
        }
    }
    folderMenu?.let { grp ->
        ActionSheet(
            grp.title,
            grp.subtitle,
            listOf(
                SheetAction(Icons.Rounded.FolderOff, stringResource(R.string.library_excludeFolder)) {
                    prefs.update { it.copy(excludedFolders = it.excludedFolders + grp.subtitle) }
                },
            ),
            { folderMenu = null },
        )
    }
    if (showExcluded) {
        ActionSheet(
            stringResource(R.string.library_excludedTitle),
            null,
            excluded.map { path ->
                val label = path.trimEnd('/').substringAfterLast('/').ifBlank { path }
                SheetAction(Icons.Rounded.Restore, "${stringResource(R.string.library_restoreFolder)}: $label") {
                    prefs.update { it.copy(excludedFolders = it.excludedFolders - path) }
                }
            },
            { showExcluded = false },
        )
    }
}
