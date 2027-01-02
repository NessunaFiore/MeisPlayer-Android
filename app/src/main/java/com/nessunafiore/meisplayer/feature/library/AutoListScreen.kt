package com.nessunafiore.meisplayer.feature.library

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.data.library.SortMode
import com.nessunafiore.meisplayer.data.library.sortedBy
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.model.Track

/** Playlists que se llenan solas: no se guardan en ningún sitio, así que no hay nada que borrar ni renombrar. */
enum class AutoList(@StringRes val label: Int, val icon: ImageVector) {
    LOCAL(R.string.library_autoLocal, Icons.Rounded.PhoneAndroid),
    YOUTUBE(R.string.library_autoYoutube, Icons.Rounded.SmartDisplay),
    /** Canciones cacheadas al 100 % para escuchar sin conexión. */
    OFFLINE(R.string.playlists_offline, Icons.Rounded.CloudDone),
}

@Composable
fun AutoListScreen(kind: AutoList, nav: NavState) {
    val library = libraryViewModel()
    val content by library.content.collectAsState()
    when (kind) {
        AutoList.LOCAL -> {
            val access = rememberAudioAccess(library::rescan)
            val scanning by library.scanning.collectAsState()
            Page(kind, if (content.ready) content.local else null, nav) {
                when {
                    !access.granted -> AudioPermissionPanel(access.request)
                    scanning -> LoadingState(Modifier.padding(Space.s6))
                    else -> EmptyState(stringResource(R.string.state_emptyTitle), stringResource(R.string.library_empty), Modifier)
                }
            }
        }
        AutoList.YOUTUBE -> Page(kind, if (content.ready) content.online else null, nav) {
            EmptyState(stringResource(R.string.state_emptyTitle), stringResource(R.string.library_autoYoutubeEmpty), Modifier)
        }
        AutoList.OFFLINE -> {
            val vm = playlistsViewModel()
            val tracks by vm.offline.collectAsState()
            LaunchedEffect(Unit) { vm.loadOffline() }
            Page(kind, tracks, nav) { EmptyState(stringResource(R.string.playlists_offlineEmpty), modifier = Modifier) }
        }
    }
}

@Composable
private fun Page(kind: AutoList, found: List<Track>?, nav: NavState, empty: @Composable () -> Unit) {
    val settings by settingsViewModel().state.collectAsState()
    val mode = SortMode.fromKey(settings.sort)
    val tracks = remember(found, mode) { if (kind == AutoList.OFFLINE) found else found?.sortedBy(mode) }
    val title = stringResource(kind.label)
    val source = remember(kind, title, tracks) { ListSource.Auto(kind, title, tracks.orEmpty()) }
    DetailPage(source, title, stringResource(R.string.library_auto), null, tracks, nav, kind.icon, empty = empty)
}
