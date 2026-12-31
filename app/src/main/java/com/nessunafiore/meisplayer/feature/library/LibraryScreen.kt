package com.nessunafiore.meisplayer.feature.library

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Chip
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.PullRefresh
import com.nessunafiore.meisplayer.data.library.Group
import com.nessunafiore.meisplayer.feature.shell.NavState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class LibTab { SONGS, ALBUMS, ARTISTS, LISTS, FOLDERS }

private fun audioPermission() =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

/** Biblioteca: Canciones, Álbumes, Artistas, Listas y Carpetas; al abrir un álbum, artista o carpeta se muestra a pantalla completa. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(nav: NavState) {
    val library = libraryViewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tabs = remember {
        listOf(
            LibTab.SONGS to R.string.library_songs,
            LibTab.ALBUMS to R.string.library_albums,
            LibTab.ARTISTS to R.string.library_artists,
            LibTab.LISTS to R.string.library_playlists,
            LibTab.FOLDERS to R.string.library_folderNames,
        )
    }
    val pager = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val rowState = rememberLazyListState()
    var openGroup by remember { mutableStateOf<Pair<GroupKind, Group>?>(null) }
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, audioPermission()) == PackageManager.PERMISSION_GRANTED) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok; if (ok) library.rescan() }
    LaunchedEffect(granted) { if (granted) library.rescan() }
    LaunchedEffect(pager.currentPage) { rowState.animateScrollToItem(pager.currentPage) }

    openGroup?.let { (kind, group) ->
        BackHandler { openGroup = null }
        GroupDetail(kind = kind, group = group)
        return
    }

    Column(Modifier.fillMaxSize()) {
        PageTitle(stringResource(R.string.nav_library))
        if (!granted) {
            EmptyState(stringResource(R.string.perm_title), stringResource(R.string.perm_text), Modifier.fillMaxWidth().padding(Space.s4))
            PillButton(stringResource(R.string.perm_grant), { request.launch(audioPermission()) }, Modifier.padding(horizontal = Space.s4), primary = true)
        }
        LazyRow(
            state = rowState,
            modifier = Modifier.padding(bottom = Space.s3),
            contentPadding = PaddingValues(horizontal = Space.s4),
            horizontalArrangement = Arrangement.spacedBy(Space.s2),
        ) {
            items(tabs.size) { i ->
                Chip(stringResource(tabs[i].second), pager.currentPage == i, { scope.launch { pager.animateScrollToPage(i) } })
            }
        }
        PullRefresh(
            onRefresh = {
                if (granted) {
                    library.rescan()
                    delay(500)
                }
            },
            modifier = Modifier.weight(1f),
        ) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                when (tabs[page].first) {
                    LibTab.SONGS -> SongsTab()
                    LibTab.ALBUMS -> GroupsTab(kind = GroupKind.ALBUM, onOpen = { openGroup = GroupKind.ALBUM to it })
                    LibTab.ARTISTS -> GroupsTab(kind = GroupKind.ARTIST, onOpen = { openGroup = GroupKind.ARTIST to it })
                    LibTab.LISTS -> PlaylistsTab(nav)
                    LibTab.FOLDERS -> GroupsTab(kind = GroupKind.FOLDER, onOpen = { openGroup = GroupKind.FOLDER to it })
                }
            }
        }
    }
}
