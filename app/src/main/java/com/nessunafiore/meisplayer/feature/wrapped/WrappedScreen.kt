package com.nessunafiore.meisplayer.feature.wrapped

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.wrapped.WrappedNotice
import com.nessunafiore.meisplayer.wrapped.WrappedPeriod
import com.nessunafiore.meisplayer.wrapped.WrappedShare
import com.nessunafiore.meisplayer.wrapped.WrappedSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class SlideKind { INTRO, MINUTES, TRIVIA_ARTIST, TOP_ARTIST, TOP_5_ARTISTS, TRIVIA_SONG, TOP_SONGS, SUMMARY }

/** Pantalla completa de historias del Wrapped anual con música real, trivias y cierre limpio. */
@Composable
fun WrappedScreen(
    summary: WrappedSummary,
    onSaveTopPlaylist: suspend (WrappedPeriod, String) -> List<Track>,
    onClose: () -> Unit,
    onSavedGoExplore: () -> Unit,
) {
    val context = LocalContext.current
    val periodLabel = WrappedNotice.periodLabel(context, summary.period)
    val toast = LocalToast.current
    val player = playerViewModel()
    val scope = rememberCoroutineScope()

    val slides = remember(summary) {
        buildList {
            add(SlideKind.INTRO)
            add(SlideKind.MINUTES)
            if (summary.isAnnual && summary.artistTrivia != null) add(SlideKind.TRIVIA_ARTIST)
            if (summary.topArtists.isNotEmpty()) add(SlideKind.TOP_ARTIST)
            if (summary.isAnnual && summary.topArtists.size >= 2) add(SlideKind.TOP_5_ARTISTS)
            if (summary.isAnnual && summary.songTrivia != null) add(SlideKind.TRIVIA_SONG)
            if (summary.topSongs.isNotEmpty()) add(SlideKind.TOP_SONGS)
            add(SlideKind.SUMMARY)
        }
    }

    var idx by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var artistAnswer by remember { mutableStateOf<String?>(null) }
    var songAnswer by remember { mutableStateOf<String?>(null) }
    var lastPlayedId by remember { mutableStateOf<String?>(null) }

    val kind = slides[idx.coerceIn(0, slides.lastIndex)]
    val isTrivia = (kind == SlideKind.TRIVIA_ARTIST && artistAnswer == null) || (kind == SlideKind.TRIVIA_SONG && songAnswer == null)
    val isInteractive = kind == SlideKind.TRIVIA_ARTIST || kind == SlideKind.TRIVIA_SONG || kind == SlideKind.SUMMARY

    val slideTrack: Track? = remember(kind, summary) {
        when (kind) {
            SlideKind.INTRO, SlideKind.TOP_ARTIST -> summary.topArtists.getOrNull(0)?.sample ?: summary.topSongs.getOrNull(0)?.track
            SlideKind.MINUTES -> summary.topArtists.getOrNull(1)?.sample ?: summary.topSongs.getOrNull(0)?.track
            SlideKind.TRIVIA_ARTIST -> summary.topArtists.getOrNull(2)?.sample ?: summary.topSongs.getOrNull(1)?.track
            SlideKind.TOP_5_ARTISTS -> summary.topArtists.getOrNull(3)?.sample ?: summary.topArtists.getOrNull(1)?.sample
            SlideKind.TRIVIA_SONG -> summary.topSongs.getOrNull(2)?.track ?: summary.topSongs.getOrNull(1)?.track
            SlideKind.TOP_SONGS, SlideKind.SUMMARY -> summary.topSongs.getOrNull(0)?.track
        }
    }

    val (bgMode, lavaColors, solidColor) = when (kind) {
        SlideKind.INTRO -> Triple(BgMode.LAVA, seasonLava(summary.quarter), Color.Black)
        SlideKind.MINUTES -> Triple(BgMode.LAVA, listOf(Color(0xFF0EA5E9), Color(0xFF6366F1), Color(0xFF14B8A6)), Color.Black)
        SlideKind.TRIVIA_ARTIST -> Triple(BgMode.SOLID, emptyList(), Color(0xFF2E1065))
        SlideKind.TOP_ARTIST -> Triple(BgMode.BLUR, emptyList(), Color.Black)
        SlideKind.TOP_5_ARTISTS -> Triple(BgMode.SOLID, emptyList(), Color(0xFF115E59))
        SlideKind.TRIVIA_SONG -> Triple(BgMode.LAVA, listOf(Color(0xFFF97316), Color(0xFFE11D48), Color(0xFFEAB308)), Color.Black)
        SlideKind.TOP_SONGS -> Triple(BgMode.BLUR, emptyList(), Color.Black)
        SlideKind.SUMMARY -> Triple(BgMode.LAVA, seasonLava(summary.quarter), Color.Black)
    }

    val exitWrapped = {
        if (player.ui.value.isPlaying) player.toggle()
        onClose()
    }
    BackHandler { exitWrapped() }

    // Reproduce la canción correspondiente al artista/historia actual.
    LaunchedEffect(slideTrack?.id, muted) {
        val track = slideTrack ?: return@LaunchedEffect
        if (muted) {
            if (player.ui.value.isPlaying) player.toggle()
        } else if (lastPlayedId != track.id) {
            lastPlayedId = track.id
            player.playTracks(listOf(track), 0)
        }
    }

    // Avance automático de barras de progreso (~9.5 s a 10.5 s por historia).
    LaunchedEffect(idx, paused, isTrivia) {
        progress = 0f
        if (paused || isTrivia || kind == SlideKind.SUMMARY) return@LaunchedEffect
        val durationMs = if (kind == SlideKind.TOP_ARTIST || kind == SlideKind.TOP_5_ARTISTS || kind == SlideKind.TOP_SONGS) 10_500L else 9_500L
        val stepMs = 50L
        var elapsed = 0L
        while (elapsed < durationMs) {
            delay(stepMs)
            elapsed += stepMs
            progress = (elapsed.toFloat() / durationMs).coerceIn(0f, 1f)
        }
        if (idx < slides.lastIndex) idx++ else paused = true
    }

    val playlistName = stringResource(R.string.wrapped_playlistName, periodLabel)
    val savedMsg = stringResource(R.string.wrapped_savedToast, playlistName)

    Box(Modifier.fillMaxSize()) {
        WrappedBackground(bgMode, slideTrack?.coverUrl, lavaColors, solidColor)

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Barras segmentadas + controles superiores (silenciar, pausar, cerrar X)
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    slides.indices.forEach { i ->
                        val fill = when {
                            i < idx -> 1f
                            i == idx -> progress
                            else -> 0f
                        }
                        Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color(0x44FFFFFF))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(Color(0xFFF472B6)))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("MeisPlayer $periodLabel", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White, modifier = Modifier.weight(1f))
                    RoundAction(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, stringResource(R.string.player_volume)) { muted = !muted }
                    RoundAction(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, stringResource(if (paused) R.string.player_play else R.string.player_pause)) {
                        paused = !paused
                        if (paused && player.ui.value.isPlaying) player.toggle()
                        else if (!paused && !muted && !player.ui.value.isPlaying) player.toggle()
                    }
                    RoundAction(Icons.Rounded.Close, stringResource(R.string.common_close), exitWrapped)
                }
            }

            // Contenido de la historia + zonas laterales para retroceder/avanzar
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (!isInteractive) {
                    Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null) { if (idx > 0) idx-- })
                        Box(Modifier.weight(2f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null) { if (idx < slides.lastIndex) idx++ })
                    }
                }
                Box(Modifier.fillMaxSize().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
                    when (kind) {
                        SlideKind.INTRO -> SlideIntro(periodLabel, summary.isAnnual)
                        SlideKind.MINUTES -> SlideMinutes(summary)
                        SlideKind.TRIVIA_ARTIST -> summary.artistTrivia?.let { tr ->
                            SlideTrivia(
                                badge = stringResource(R.string.wrapped_trivia1Tag),
                                question = stringResource(R.string.wrapped_trivia1Q),
                                hint = stringResource(R.string.wrapped_triviaHintArtist),
                                trivia = tr,
                                answer = artistAnswer,
                                roundCover = true,
                                rightMsg = stringResource(R.string.wrapped_rightArtist, tr.correctId),
                                wrongMsg = stringResource(R.string.wrapped_wrongArtist, tr.correctId),
                                continueLabel = stringResource(R.string.wrapped_seeResult),
                                onPick = { artistAnswer = it },
                                onContinue = { paused = false; idx++ },
                            )
                        }
                        SlideKind.TOP_ARTIST -> SlideTopArtist(summary)
                        SlideKind.TOP_5_ARTISTS -> SlideTop5Artists(summary)
                        SlideKind.TRIVIA_SONG -> summary.songTrivia?.let { tr ->
                            val title = summary.topSongs.firstOrNull()?.track?.title.orEmpty()
                            SlideTrivia(
                                badge = stringResource(R.string.wrapped_trivia2Tag),
                                question = stringResource(R.string.wrapped_trivia2Q, summary.year.toString()),
                                hint = stringResource(R.string.wrapped_triviaHintSong),
                                trivia = tr,
                                answer = songAnswer,
                                roundCover = false,
                                rightMsg = stringResource(R.string.wrapped_rightSong, title),
                                wrongMsg = stringResource(R.string.wrapped_wrongSong, title),
                                continueLabel = stringResource(R.string.wrapped_revealSongs),
                                onPick = { songAnswer = it },
                                onContinue = { paused = false; idx++ },
                            )
                        }
                        SlideKind.TOP_SONGS -> SlideTopSongs(summary)
                        SlideKind.SUMMARY -> SlideSummary(
                            summary,
                            onSaveAndPlay = {
                                scope.launch {
                                    val saved = onSaveTopPlaylist(summary.period, playlistName)
                                    if (saved.isNotEmpty()) player.playTracks(saved, 0)
                                    toast(savedMsg)
                                    onSavedGoExplore()
                                }
                            },
                            onShare = { scope.launch { WrappedShare.share(context, summary) } },
                        )
                    }
                }
            }

            // Barra inferior con la canción de fondo actual
            slideTrack?.let { t ->
                Row(
                    Modifier.fillMaxWidth().background(Color(0x66000000)).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Cover(t.coverUrl, 38.dp, shape = RoundedCornerShape(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(t.artist, fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("${idx + 1} / ${slides.size}", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun RoundAction(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.padding(start = 6.dp).size(34.dp).clip(CircleShape).background(Color(0x66000000)).border(1.dp, Color(0x33FFFFFF), CircleShape),
    ) { Icon(icon, desc, tint = Color.White, modifier = Modifier.size(18.dp)) }
}
