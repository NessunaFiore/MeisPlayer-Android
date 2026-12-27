package com.nessunafiore.meisplayer.feature.shell

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.nessunafiore.meisplayer.AppGraph
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.feature.about.AboutScreen
import com.nessunafiore.meisplayer.feature.downloads.DownloadsScreen
import com.nessunafiore.meisplayer.feature.explore.CollectionScreen
import com.nessunafiore.meisplayer.feature.explore.ExploreScreen
import com.nessunafiore.meisplayer.feature.library.LibraryScreen
import com.nessunafiore.meisplayer.feature.library.PlaylistDetailScreen
import com.nessunafiore.meisplayer.feature.lyrics.KaraokeScreen
import com.nessunafiore.meisplayer.feature.player.MiniPlayer
import com.nessunafiore.meisplayer.feature.player.NowPlayingScreen
import com.nessunafiore.meisplayer.feature.search.SearchScreen
import com.nessunafiore.meisplayer.feature.settings.EqualizerScreen
import com.nessunafiore.meisplayer.feature.settings.SettingsScreen
import com.nessunafiore.meisplayer.update.UpdateState
import kotlinx.coroutines.launch

/** Raíz de la interfaz: barra superior, contenido de la pestaña o ruta, mini reproductor y barra inferior. */
@Composable
fun MeisRoot(graph: AppGraph, updateAsked: Int, onLanguageChanged: () -> Unit) {
    val settings by graph.settings.state.collectAsState()
    val nav = remember { NavState() }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val toast: (String) -> Unit = { msg -> scope.launch { snack.showSnackbar(msg) } }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) { if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
    LaunchedEffect(updateAsked) {
        if (updateAsked == 0) return@LaunchedEffect
        nav.nowPlaying = false
        nav.push(Route.About)
        if (graph.updater.state.value == UpdateState.Idle) graph.updater.check()
    }
    val p = Meis.palette

    CompositionLocalProvider(LocalGraph provides graph, LocalToast provides toast) {
        val player = graph.player
        val kinds = mapOf(
            com.nessunafiore.meisplayer.streaming.StreamException.Kind.BOT_CHECK to androidx.compose.ui.res.stringResource(com.nessunafiore.meisplayer.R.string.error_botCheck),
            com.nessunafiore.meisplayer.streaming.StreamException.Kind.UNPLAYABLE to androidx.compose.ui.res.stringResource(com.nessunafiore.meisplayer.R.string.error_unplayable),
            com.nessunafiore.meisplayer.streaming.StreamException.Kind.NETWORK to androidx.compose.ui.res.stringResource(com.nessunafiore.meisplayer.R.string.error_networkStream),
            com.nessunafiore.meisplayer.streaming.StreamException.Kind.UNKNOWN to androidx.compose.ui.res.stringResource(com.nessunafiore.meisplayer.R.string.error_playFailed),
        )
        var party by remember { mutableStateOf(false) }
        val linked by graph.link.state.collectAsState()
        val partyThere = androidx.compose.ui.res.stringResource(com.nessunafiore.meisplayer.R.string.party_remote, linked.pcName.orEmpty())
        LaunchedEffect(linked.playback.party) { if (linked.playback.party != null) toast(partyThere) }
        var remote by remember { mutableStateOf(false) }
        val refused = androidx.compose.ui.res.stringResource(com.nessunafiore.meisplayer.R.string.link_refused)
        LaunchedEffect(Unit) { graph.link.refused.collect { toast(refused) } }
        com.nessunafiore.meisplayer.feature.party.OnlineNotices(toast)
        var askLogin by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            graph.resolver.failures.collect { failure ->
                val k = failure.kind
                // Bloqueo anti-robot sin sesión: se ofrece iniciarla en vez de solo avisar.
                if (k == com.nessunafiore.meisplayer.streaming.StreamException.Kind.BOT_CHECK && !graph.innerTube.hasSession()) askLogin = true
                else if (k == com.nessunafiore.meisplayer.streaming.StreamException.Kind.UNPLAYABLE) kinds[k]?.let(toast)
                else kinds[k]?.let { scope.launch { snack.showSnackbar("$it\n\n${failure.detail}", withDismissAction = true, duration = androidx.compose.material3.SnackbarDuration.Indefinite) } }
            }
        }
        if (askLogin) com.nessunafiore.meisplayer.core.ui.ConfirmDialog(
            androidx.compose.ui.res.stringResource(com.nessunafiore.meisplayer.R.string.login_needed),
            onConfirm = { askLogin = false; nav.nowPlaying = false; nav.push(Route.Login) },
            onDismiss = { askLogin = false },
            confirmLabel = androidx.compose.ui.res.stringResource(com.nessunafiore.meisplayer.R.string.settings_cookies),
        )
        com.nessunafiore.meisplayer.feature.account.ProfilePrompt()
        val ui by player.ui.collectAsState()
        BackHandler(enabled = nav.stack.isNotEmpty() && !nav.nowPlaying) { nav.pop() }

        Box(Modifier.fillMaxSize().background(p.bg)) {
            Column(Modifier.fillMaxSize().imePadding()) {
                TopBar(nav)
                Box(Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = (nav.top ?: nav.tab) as Any,
                        transitionSpec = { (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 24 }) togetherWith fadeOut(tween(120)) },
                        label = "screen",
                    ) { key -> Content(key, nav, onLanguageChanged) }
                }
                com.nessunafiore.meisplayer.feature.link.RemoteStrip { remote = true }
                AnimatedVisibility(ui.current != null, enter = slideInVertically(tween(300)) { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    MiniPlayer(onOpen = { nav.nowPlaying = true })
                }
                BottomBar(nav)
            }
            AnimatedVisibility(nav.nowPlaying, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                NowPlayingScreen(onClose = { nav.nowPlaying = false }, onOpenDevices = { remote = true }, onOpenParty = { party = true }, onOpenEqualizer = { nav.nowPlaying = false; nav.push(Route.Equalizer) })
            }
            if (party) com.nessunafiore.meisplayer.feature.party.PartySheet { party = false }
            if (remote) com.nessunafiore.meisplayer.feature.link.RemoteSheet { remote = false }
            SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 150.dp)) { Snackbar(it, containerColor = p.surfaceRaised, contentColor = p.text) }
        }
    }
}

@Composable
private fun Content(key: Any, nav: NavState, onLanguageChanged: () -> Unit) {
    when (key) {
        Route.Search -> SearchScreen(nav)
        Route.Settings -> SettingsScreen(nav, onLanguageChanged)
        Route.About -> AboutScreen()
        Route.Equalizer -> EqualizerScreen()
        Route.Login -> com.nessunafiore.meisplayer.feature.settings.LoginScreen(nav)
        Route.Spotify -> {
            val settings = LocalGraph.current.settings
            com.nessunafiore.meisplayer.feature.spotify.SpotifyScreen { settings.update { it.copy(spotifyApi = false) }; nav.pop() }
        }
        is Route.Collection -> CollectionScreen(key.browseId, key.title, nav, key.inLibrary)
        is Route.PlaylistDetail -> PlaylistDetailScreen(key.id, key.name, nav)
        Tab.EXPLORE -> ExploreScreen(nav)
        Tab.LIBRARY -> LibraryScreen(nav)
        Tab.KARAOKE -> KaraokeScreen()
        Tab.DOWNLOADS -> DownloadsScreen()
    }
}
