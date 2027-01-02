package com.nessunafiore.meisplayer.feature.shell

import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.nessunafiore.meisplayer.feature.skins.ScreenBars
import com.nessunafiore.meisplayer.feature.library.LibrarySearchScreen
import com.nessunafiore.meisplayer.feature.library.GroupScreen
import com.nessunafiore.meisplayer.feature.settings.SettingsPage
import com.nessunafiore.meisplayer.feature.settings.SettingsSectionScreen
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.AppGraph
import com.nessunafiore.meisplayer.data.settings.Skin
import com.nessunafiore.meisplayer.feature.cassette.CassetteScreen
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.feature.about.AboutScreen
import com.nessunafiore.meisplayer.feature.about.updateViewModel
import com.nessunafiore.meisplayer.feature.downloads.DownloadsScreen
import com.nessunafiore.meisplayer.feature.explore.ArtistScreen
import com.nessunafiore.meisplayer.feature.explore.CollectionScreen
import com.nessunafiore.meisplayer.feature.explore.ExploreScreen
import com.nessunafiore.meisplayer.feature.library.LibraryScreen
import com.nessunafiore.meisplayer.feature.library.AutoListScreen
import com.nessunafiore.meisplayer.feature.library.PlaylistDetailScreen
import com.nessunafiore.meisplayer.feature.link.linkViewModel
import com.nessunafiore.meisplayer.feature.lyrics.KaraokeScreen
import com.nessunafiore.meisplayer.feature.mp3.Mp3Screen
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.feature.player.MiniPlayer
import com.nessunafiore.meisplayer.feature.player.NowPlayingScreen
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.search.SearchScreen
import com.nessunafiore.meisplayer.feature.settings.EqualizerScreen
import com.nessunafiore.meisplayer.feature.settings.SettingsScreen
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel
import com.nessunafiore.meisplayer.feature.wrapped.WrappedPopup
import com.nessunafiore.meisplayer.feature.wrapped.WrappedScreen
import kotlinx.coroutines.launch

/** Raíz de la interfaz: barra superior, contenido de la pestaña o ruta, mini reproductor y barra inferior. */
@Composable
fun MeisRoot(graph: AppGraph, updateAsked: Int, wrappedAsked: Int = 0, onLanguageChanged: () -> Unit) {
    val settings by graph.settings.state.collectAsState()
    CompositionLocalProvider(LocalGraph provides graph) {
        when (settings.skin) {
            Skin.CASSETTE -> CassetteScreen()
            Skin.MP3 -> Mp3Screen()
            Skin.NONE -> Shell(updateAsked, wrappedAsked, onLanguageChanged)
        }
    }
}

@Composable
private fun Shell(updateAsked: Int, wrappedAsked: Int, onLanguageChanged: () -> Unit) {
    val graph = LocalGraph.current
    val updates = updateViewModel()
    val nav = graphViewModel { NavState() }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val toast: (String) -> Unit = { msg -> scope.launch { snack.showSnackbar(msg) } }
    val wrapped by graph.wrapped.state.collectAsState()
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) { if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
    LaunchedEffect(updateAsked) {
        if (updateAsked == 0) return@LaunchedEffect
        nav.nowPlaying = false
        nav.push(Route.About)
        updates.checkIfIdle()
    }
    LaunchedEffect(wrappedAsked) {
        if (wrappedAsked == 0) return@LaunchedEffect
        nav.nowPlaying = false
        graph.wrapped.refresh()
        nav.wrappedOpen = true
    }
    val p = Meis.palette

    CompositionLocalProvider(LocalToast provides toast) {
        val player = playerViewModel()
        val link = linkViewModel()
        var party by remember { mutableStateOf(false) }
        val linked by link.state.collectAsState()
        val partyThere = androidx.compose.ui.res.stringResource(com.nessunafiore.meisplayer.R.string.party_remote, linked.pcName.orEmpty())
        LaunchedEffect(linked.playback.party) { if (linked.playback.party != null) toast(partyThere) }
        var remote by remember { mutableStateOf(false) }
        val refused = androidx.compose.ui.res.stringResource(com.nessunafiore.meisplayer.R.string.link_refused)
        LaunchedEffect(Unit) { link.refused.collect { toast(refused) } }
        LaunchedEffect(Unit) {
            graph.link.openWrapped.collect {
                nav.nowPlaying = false
                graph.wrapped.refresh()
                nav.wrappedOpen = true
            }
        }
        com.nessunafiore.meisplayer.feature.party.OnlineNotices(toast)
        com.nessunafiore.meisplayer.feature.downloads.StoragePrompt()
        PlaybackNotices(snack) { nav.nowPlaying = false; nav.push(Route.Login) }
        com.nessunafiore.meisplayer.feature.account.ProfilePrompt()
        val ui by player.ui.collectAsState()
        if (nav.overCover != null) ScreenBars(darkTop = false, darkBottom = null)
        val places = rememberSaveableStateHolder()
        val visited = remember { HashSet<String>() }
        // Lo que se cerró se olvida: si se abre otra vez, empieza arriba.
        LaunchedEffect(nav.stack.toList()) {
            val open = nav.stack.map { it.toString() }
            visited.filter { it !in open }.forEach { places.removeState(it); visited.remove(it) }
            visited += open
        }
        BackHandler(enabled = nav.stack.isNotEmpty() && !nav.nowPlaying) { nav.pop() }

        Box(Modifier.fillMaxSize().background(p.bg)) {
            Column(Modifier.fillMaxSize().imePadding()) {
                Box(Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = (nav.top ?: nav.tab) as Any,
                        transitionSpec = { (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 24 }) togetherWith fadeOut(tween(120)) },
                        label = "screen",
                    ) { key ->
                        // Al volver, cada pantalla sigue donde estaba.
                        places.SaveableStateProvider(key.toString()) {
                            Column(Modifier.fillMaxSize()) {
                                val route = key as? Route
                                if (route?.immersive != true) TopBar(nav, route, key as? Tab ?: nav.tab)
                                Box(Modifier.weight(1f)) { Content(key, nav, onLanguageChanged) }
                            }
                        }
                    }
                }
                com.nessunafiore.meisplayer.feature.sync.MovedCard()
                com.nessunafiore.meisplayer.feature.sync.ConflictCard()
                com.nessunafiore.meisplayer.feature.sync.ResumeCard()
                com.nessunafiore.meisplayer.feature.link.RemoteStrip { remote = true }
                AnimatedVisibility(ui.current != null, enter = slideInVertically(tween(300)) { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    MiniPlayer(onOpen = { nav.nowPlaying = true })
                }
                BottomBar(nav)
            }
            AnimatedVisibility(nav.nowPlaying, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                NowPlayingScreen(onClose = { nav.nowPlaying = false }, onOpenDevices = { remote = true }, onOpenParty = { party = true }, onOpenEqualizer = { nav.nowPlaying = false; nav.push(Route.Equalizer) })
            }
            val news = graphViewModel { com.nessunafiore.meisplayer.feature.news.NewsViewModel(news) }
            val skins = graphViewModel { com.nessunafiore.meisplayer.feature.settings.SkinViewModel(skins) }
            val fresh by news.open.collectAsState()
            if (fresh) com.nessunafiore.meisplayer.feature.news.NewsDialog(
                onThemes = { news.seen(); skins.open = true; nav.nowPlaying = false; nav.push(Route.Settings); nav.push(Route.SettingsSection(SettingsPage.APPEARANCE)) }, onClose = news::seen,
            )
            if (!fresh && wrapped.showPopup && !nav.wrappedOpen && nav.tab == Tab.EXPLORE && nav.stack.isEmpty()) {
                WrappedPopup(
                    period = wrapped.period,
                    onOpen = {
                        graph.wrapped.markPopupSeen(wrapped.period)
                        nav.nowPlaying = false
                        nav.wrappedOpen = true
                    },
                    onLater = { graph.wrapped.markPopupSeen(wrapped.period) },
                )
            }
            AnimatedVisibility(nav.wrappedOpen && wrapped.summary != null, enter = fadeIn(tween(240)), exit = fadeOut(tween(200))) {
                wrapped.summary?.let { summary ->
                    WrappedScreen(
                        summary = summary,
                        onSaveTopPlaylist = { period, title -> graph.wrapped.saveTopPlaylist(period, title) },
                        onClose = { nav.wrappedOpen = false },
                        onSavedGoExplore = {
                            nav.wrappedOpen = false
                            nav.select(Tab.EXPLORE)
                        },
                    )
                }
            }
            if (party) com.nessunafiore.meisplayer.feature.party.PartySheet { party = false }
            if (remote) com.nessunafiore.meisplayer.feature.link.RemoteSheet { remote = false }
            SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 150.dp)) { Snackbar(it, containerColor = p.surfaceRaised, contentColor = p.text, dismissActionContentColor = p.textMuted) }
        }
    }
}

@Composable
private fun Content(key: Any, nav: NavState, onLanguageChanged: () -> Unit) {
    when (key) {
        Route.Search -> SearchScreen(nav)
        Route.Settings -> SettingsScreen(nav)
        is Route.SettingsSection -> SettingsSectionScreen(key.page, nav, onLanguageChanged)
        Route.About -> AboutScreen()
        Route.Equalizer -> EqualizerScreen()
        Route.Login -> com.nessunafiore.meisplayer.feature.settings.LoginScreen(nav)
        Route.Spotify -> {
            val prefs = settingsViewModel()
            com.nessunafiore.meisplayer.feature.spotify.SpotifyScreen(nav) { prefs.update { it.copy(spotifyApi = false) }; nav.pop() }
        }
        is Route.Collection -> CollectionScreen(key.browseId, key.title, nav, key.inLibrary, key.photo)
        is Route.Artist -> ArtistScreen(key, nav)
        is Route.PlaylistDetail -> PlaylistDetailScreen(key.id, key.name, nav)
        is Route.Auto -> AutoListScreen(key.kind, nav)
        is Route.LocalGroup -> GroupScreen(key.kind, key.key, nav)
        Route.LibrarySearch -> LibrarySearchScreen(nav)
        Tab.EXPLORE -> ExploreScreen(nav)
        Tab.LIBRARY -> LibraryScreen(nav)
        Tab.KARAOKE -> KaraokeScreen()
        Tab.DOWNLOADS -> DownloadsScreen()
    }
}
