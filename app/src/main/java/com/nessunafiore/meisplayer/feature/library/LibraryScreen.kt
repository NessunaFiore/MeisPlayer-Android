package com.nessunafiore.meisplayer.feature.library

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.data.library.SortMode
import com.nessunafiore.meisplayer.data.library.sortedBy
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState

private enum class LibTab { SONGS, ALBUMS, ARTISTS, FOLDERS, LISTS }

private fun audioPermission() =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

/** Biblioteca: Canciones, Álbumes, Artistas, Carpetas y Listas, con Reproducir / Aleatorio como en el escritorio. */
@Composable
fun LibraryScreen(nav: NavState) {
    val player = playerViewModel()
    val library = libraryViewModel()
    val prefs = settingsViewModel()
    val context = LocalContext.current
    val songs by library.songs.collectAsState()
    val scanning by library.scanning.collectAsState()
    val settings by prefs.state.collectAsState()
    var tab by rememberSaveable { mutableStateOf(LibTab.SONGS) }
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, audioPermission()) == PackageManager.PERMISSION_GRANTED) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok; if (ok) library.rescan() }
    LaunchedEffect(granted) { if (granted) library.rescan() }

    Column(Modifier.fillMaxSize()) {
        PageTitle(stringResource(R.string.nav_library))
        if (!granted) {
            EmptyState(stringResource(R.string.perm_title), stringResource(R.string.perm_text), Modifier.fillMaxWidth().padding(Space.s4))
            PillButton(stringResource(R.string.perm_grant), { request.launch(audioPermission()) }, Modifier.padding(horizontal = Space.s4), primary = true)
        }
        Row(Modifier.padding(horizontal = Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            PillButton(stringResource(R.string.library_playAll), { player.playTracks(songs.sortedBy(SortMode.fromKey(settings.sort))) }, icon = Icons.Rounded.PlayArrow, primary = true, enabled = songs.isNotEmpty())
            PillButton(stringResource(R.string.library_shuffle), { player.playTracks(songs, shuffle = true) }, icon = Icons.Rounded.Shuffle, enabled = songs.isNotEmpty())
            PillButton(stringResource(R.string.library_rescan), { library.rescan() }, icon = Icons.Rounded.Refresh, enabled = granted && !scanning)
        }
        val chips = listOf(LibTab.SONGS to R.string.library_songs, LibTab.LISTS to R.string.library_playlists, LibTab.ALBUMS to R.string.library_albums, LibTab.ARTISTS to R.string.library_artists, LibTab.FOLDERS to R.string.library_folderNames)
        LazyRow(Modifier.padding(vertical = Space.s3), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            items(chips.size) { i -> com.nessunafiore.meisplayer.core.ui.Chip(stringResource(chips[i].second), tab == chips[i].first, { tab = chips[i].first }) }
        }
        when (tab) {
            LibTab.SONGS -> SongsTab()
            LibTab.ALBUMS -> GroupsTab(kind = GroupKind.ALBUM)
            LibTab.ARTISTS -> GroupsTab(kind = GroupKind.ARTIST)
            LibTab.FOLDERS -> GroupsTab(kind = GroupKind.FOLDER)
            LibTab.LISTS -> PlaylistsTab(nav)
        }
    }
}
