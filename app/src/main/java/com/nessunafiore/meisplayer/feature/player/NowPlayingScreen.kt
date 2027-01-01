package com.nessunafiore.meisplayer.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.pressScale
import com.nessunafiore.meisplayer.core.ui.rememberCoverTint
import com.nessunafiore.meisplayer.feature.link.linkViewModel
import com.nessunafiore.meisplayer.feature.lyrics.LyricsPane
import com.nessunafiore.meisplayer.feature.party.partyViewModel
import kotlinx.coroutines.launch

private enum class Pane { PLAYER, LYRICS, QUEUE }

/** Reproductor a pantalla completa: fondo desenfocado, portada que "respira" al pausar, onda de posición y gesto de bajar para cerrar. */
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
    val scope = rememberCoroutineScope()
    val dragY = remember { Animatable(0f) }
    BackHandler { if (pane != Pane.PLAYER) pane = Pane.PLAYER else onClose() }

    val track = ui.current
    val tint by animateColorAsState(rememberCoverTint(track?.coverUrl) ?: Color.Unspecified, label = "tint")
    val coverScale by animateFloatAsState(if (ui.isPlaying) 1f else 0.84f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "cover")
    val white = Color.White

    Box(
        Modifier.fillMaxSize().graphicsLayer { translationY = dragY.value; alpha = 1f - (dragY.value / 1800f).coerceIn(0f, 0.5f) }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { scope.launch { if (dragY.value > 320f) onClose() else dragY.animateTo(0f, spring()) } },
                    onDragCancel = { scope.launch { dragY.animateTo(0f, spring()) } },
                ) { change, amount -> change.consume(); scope.launch { dragY.snapTo((dragY.value + amount).coerceAtLeast(0f)) } }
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
                pane, Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = { (fadeIn() + slideInVertically { it / 12 }) togetherWith (fadeOut() + slideOutVertically { -it / 12 }) }, label = "pane",
            ) { current ->
                when (current) {
                    Pane.QUEUE -> QueuePane()
                    Pane.LYRICS -> LyricsPane(track, showToolbar = false, textColor = white)
                    Pane.PLAYER -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Cover(
                            track.coverUrl, 240.dp,
                            Modifier.fillMaxWidth(0.66f).aspectRatio(1f).graphicsLayer { scaleX = coverScale; scaleY = coverScale }
                                .shadow(28.dp, androidx.compose.foundation.shape.RoundedCornerShape(24.dp), ambientColor = Color.Black, spotColor = Color.Black),
                            androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                        )
                        com.nessunafiore.meisplayer.feature.lyrics.LyricsPreview(track, { pane = Pane.LYRICS }, Modifier.padding(top = Space.s5))
                    }
                }
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = Space.s6, vertical = Space.s3), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.headlineMedium, color = white, maxLines = 2)
                    Ellipsis(track.artist, color = white.copy(alpha = 0.7f))
                    placeName()?.let { PlaceLabel(it, Modifier.clickable(onClick = onOpenDevices).padding(top = Space.s1)) }
                }
                val fav = track.id in favorites
                IconBtn(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(if (fav) R.string.menu_favoriteRemove else R.string.menu_favoriteAdd), { player.toggleFavorite(track) }, tint = if (fav) p.accent else white)
            }
            Position(player, ui.durationMs, white.copy(alpha = 0.75f))
            TransportControls(ui, Modifier.padding(vertical = Space.s4), tintAll = white)
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.s6, vertical = Space.s2), horizontalArrangement = Arrangement.SpaceBetween) {
                PaneButton(Icons.Rounded.Subtitles, stringResource(R.string.player_lyrics), pane == Pane.LYRICS) { pane = if (pane == Pane.LYRICS) Pane.PLAYER else Pane.LYRICS }
                PaneButton(Icons.Rounded.Equalizer, stringResource(R.string.settings_equalizer), false, onOpenEqualizer)
                PaneButton(Icons.Rounded.QueueMusic, stringResource(R.string.player_queue), pane == Pane.QUEUE) { pane = if (pane == Pane.QUEUE) Pane.PLAYER else Pane.QUEUE }
            }
        }
    }
    if (menu) track?.let { TrackMenu(it, { menu = false }) }
}

@Composable
private fun PaneButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val p = Meis.palette
    val bg by animateColorAsState(if (selected) p.accent else Color.White.copy(alpha = 0.14f), label = "pane")
    val fg = if (selected) p.onAccent else Color.White
    Row(
        Modifier.pressScale().clip(CircleShape).background(bg).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        androidx.compose.material3.Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        Text(label, color = fg, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** Aparte del resto: la posición cambia varias veces por segundo y solo debe redibujarse esto. */
@Composable
private fun Position(player: PlayerViewModel, durationMs: Long, color: Color) {
    val pos by player.position.collectAsState()
    com.nessunafiore.meisplayer.core.ui.SeekBar(pos, durationMs, { player.seekTo(it) }, Modifier.padding(horizontal = Space.s5), textColor = color)
}
