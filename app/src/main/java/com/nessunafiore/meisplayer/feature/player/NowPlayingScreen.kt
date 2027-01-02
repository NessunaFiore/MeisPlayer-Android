package com.nessunafiore.meisplayer.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.ui.Marquee
import com.nessunafiore.meisplayer.core.ui.PullDown
import com.nessunafiore.meisplayer.core.ui.ThinSeekBar
import com.nessunafiore.meisplayer.core.ui.rememberSwipe
import com.nessunafiore.meisplayer.core.ui.swipeTracks
import com.nessunafiore.meisplayer.core.ui.swipeVertical
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.rememberCoverTint
import com.nessunafiore.meisplayer.feature.link.linkViewModel
import com.nessunafiore.meisplayer.feature.lyrics.LyricsPane
import com.nessunafiore.meisplayer.feature.party.partyViewModel

private enum class Pane { PLAYER, LYRICS, QUEUE }

/**
 * Reproductor a pantalla completa: fondo desenfocado y portada que "respira" al pausar.
 * Tocar la portada muestra la letra; deslizarla a los lados cambia de canción. Hacia arriba se abre la cola y hacia abajo
 * se vuelve a la portada o, desde ella, se cierra.
 */
@Composable
fun NowPlayingScreen(onClose: () -> Unit, onOpenDevices: () -> Unit, onOpenParty: () -> Unit, onOpenEqualizer: () -> Unit) {
    val player = playerViewModel()
    val rooms = partyViewModel()
    val link = linkViewModel()
    val ui by player.ui.collectAsState()
    val linked by link.state.collectAsState()
    val party by rooms.home.collectAsState()
    val online by rooms.room.collectAsState()
    val favorites by player.favorites.collectAsState()
    val p = Meis.palette
    var pane by remember { mutableStateOf(Pane.PLAYER) }
    var menu by remember { mutableStateOf(false) }
    val vertical = rememberSwipe()
    val sideways = rememberSwipe()
    val close by rememberUpdatedState(onClose)
    val pull = remember(vertical) { PullDown(vertical) { vertical.reset(); pane = Pane.PLAYER } }
    BackHandler { if (pane != Pane.PLAYER) pane = Pane.PLAYER else onClose() }

    val track = ui.current
    val tint by animateColorAsState(rememberCoverTint(track?.coverUrl) ?: Color.Unspecified, label = "tint")
    val coverScale by animateFloatAsState(if (ui.isPlaying) 1f else 0.84f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "cover")
    val white = Color.White

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { if (pane == Pane.PLAYER) { val y = vertical.offset.coerceAtLeast(0f); translationY = y; alpha = 1f - (y / 1800f).coerceIn(0f, 0.5f) } }
            .swipeVertical(vertical) { way ->
                if (way < 0) pane = Pane.QUEUE else if (pane != Pane.PLAYER) { vertical.reset(); pane = Pane.PLAYER } else close()
            },
    ) {
        NowPlayingBackdrop(track?.coverUrl, tint.takeIf { it != Color.Unspecified })
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.s2), verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.player_collapse), onClose, tint = white, iconSize = 32.dp)
                Box(Modifier.weight(1f))
                Box(Modifier.size(width = 36.dp, height = 5.dp).clip(CircleShape).background(white.copy(alpha = 0.35f)))
                Box(Modifier.weight(1f))
                IconBtn(Icons.Rounded.Celebration, stringResource(R.string.party_title), onOpenParty, tint = if (party.url != null || online.code != null) p.accent else white)
                if (linked.paired) IconBtn(Icons.Rounded.Devices, stringResource(R.string.link_devices), onOpenDevices, tint = if (linked.online) p.accent else white)
                IconBtn(Icons.Rounded.MoreHoriz, stringResource(R.string.player_more), { menu = true }, tint = white, enabled = track != null)
            }
            if (track == null) { EmptyState(stringResource(R.string.player_nothing)); return@Column }

            AnimatedContent(
                pane,
                // La cola y la letra acompañan al dedo; hacia arriba, también la portada.
                Modifier.weight(1f).fillMaxWidth().graphicsLayer { translationY = if (pane == Pane.PLAYER) vertical.offset.coerceAtMost(0f) / 3 else vertical.offset / 3 },
                transitionSpec = { (fadeIn() + slideInVertically { it / 12 }) togetherWith (fadeOut() + slideOutVertically { -it / 12 }) }, label = "pane",
            ) { current ->
                when (current) {
                    Pane.QUEUE -> QueuePane(Modifier.fillMaxSize().nestedScroll(pull))
                    Pane.LYRICS -> LyricsPane(track, showToolbar = false, Modifier.fillMaxSize().nestedScroll(pull), textColor = white)
                    Pane.PLAYER -> Column(
                        Modifier.fillMaxSize().swipeTracks(sideways, player::next, player::previousTrack),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        // En pantallas bajas la portada se encoge en vez de empujar la letra.
                        Box(Modifier.weight(1f, fill = false).fillMaxWidth(0.76f), Alignment.Center) {
                            val shape = RoundedCornerShape(24.dp)
                            Cover(
                                track.coverUrl, 280.dp,
                                Modifier.aspectRatio(1f).graphicsLayer { scaleX = coverScale; scaleY = coverScale; translationX = sideways.offset }
                                    .shadow(28.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                                    .clip(shape).clickable(onClickLabel = stringResource(R.string.player_lyrics)) { pane = Pane.LYRICS },
                                shape,
                            )
                        }
                        com.nessunafiore.meisplayer.feature.lyrics.LyricsPreview(track, { pane = Pane.LYRICS }, Modifier.padding(top = Space.s5))
                    }
                }
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = Space.s6, vertical = Space.s3), verticalAlignment = Alignment.CenterVertically) {
                // Con la letra o la cola abiertas, la portada queda aquí para volver.
                AnimatedVisibility(pane != Pane.PLAYER) {
                    Cover(
                        track.coverUrl, 48.dp,
                        Modifier.padding(end = Space.s3).clip(Radius.md).clickable(onClickLabel = stringResource(R.string.common_back)) { pane = Pane.PLAYER },
                    )
                }
                Column(Modifier.weight(1f)) {
                    Marquee(track.title, color = white, style = MaterialTheme.typography.headlineMedium)
                    Ellipsis(track.artist, color = white.copy(alpha = 0.7f))
                    placeName()?.let { PlaceLabel(it, Modifier.clickable(onClick = onOpenDevices).padding(top = Space.s1)) }
                }
                val fav = track.id in favorites
                IconBtn(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(if (fav) R.string.menu_favoriteRemove else R.string.menu_favoriteAdd), { player.toggleFavorite(track) }, tint = if (fav) p.accent else white)
            }
            Position(player, ui.durationMs, white.copy(alpha = 0.75f))
            TransportControls(ui, Modifier.padding(vertical = Space.s4), tintAll = white)
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.s5).padding(bottom = Space.s2), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconBtn(
                    Icons.Rounded.Subtitles, stringResource(R.string.player_lyrics), { pane = if (pane == Pane.LYRICS) Pane.PLAYER else Pane.LYRICS },
                    tint = if (pane == Pane.LYRICS) p.accent else white.copy(alpha = 0.75f), size = 48.dp,
                )
                QueueHandle(pane == Pane.QUEUE) { pane = if (pane == Pane.QUEUE) Pane.PLAYER else Pane.QUEUE }
                IconBtn(Icons.Rounded.Equalizer, stringResource(R.string.settings_equalizer), onOpenEqualizer, tint = white.copy(alpha = 0.75f), size = 48.dp)
            }
        }
    }
    if (menu) track?.let { TrackMenu(it, { menu = false }) }
}

/** Abre la cola al tocarlo; la flecha recuerda que también se desliza. */
@Composable
private fun QueueHandle(open: Boolean, onClick: () -> Unit) {
    val color = if (open) Meis.palette.accent else Color.White.copy(alpha = 0.75f)
    Column(
        Modifier.clip(CircleShape).clickable(onClick = onClick).padding(horizontal = Space.s6, vertical = Space.s1),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(if (open) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp, null, tint = color, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.player_queue), color = color, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** Aparte del resto: la posición cambia varias veces por segundo y solo debe redibujarse esto. */
@Composable
private fun Position(player: PlayerViewModel, durationMs: Long, color: Color) {
    val pos by player.position.collectAsState()
    ThinSeekBar(pos, durationMs, { player.seekTo(it) }, Modifier.padding(horizontal = Space.s6), color)
}
