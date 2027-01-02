package com.nessunafiore.meisplayer.feature.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.nessunafiore.meisplayer.core.ui.Marquee
import com.nessunafiore.meisplayer.core.ui.rememberSwipe
import com.nessunafiore.meisplayer.core.ui.swipeTracks
import com.nessunafiore.meisplayer.core.ui.swipeVertical
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.PlayButton
import com.nessunafiore.meisplayer.core.ui.rememberCoverTint

/**
 * Mini reproductor flotante, teñido con la portada: favorito y pausa a la vista. Deslizar a los lados cambia de canción;
 * hacia arriba, o al tocarlo, se abre el reproductor.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MiniPlayer(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val player = playerViewModel()
    val ui by player.ui.collectAsState()
    val favorites by player.favorites.collectAsState()
    val place = placeName()
    val track = ui.current ?: return
    var menu by remember { mutableStateOf(false) }
    val p = Meis.palette
    val raw = rememberCoverTint(track.coverUrl)
    val base by animateColorAsState(
        if (raw != null) lerp(raw, Color.Black, 0.4f) else p.surfaceRaised, label = "mini",
    )
    val shape = RoundedCornerShape(26.dp)
    val fg = if (raw != null) Color.White else p.text
    val fav = track.id in favorites
    val sideways = rememberSwipe()
    val upward = rememberSwipe()
    // Sin botones de anterior y siguiente, TalkBack los ofrece como acciones.
    val nextLabel = stringResource(R.string.player_next)
    val previousLabel = stringResource(R.string.player_previous)
    Column(
        modifier.fillMaxWidth().padding(horizontal = Space.s4).shadow(16.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape).background(Brush.horizontalGradient(listOf(base, lerp(base, p.bg, 0.5f)))).border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(nextLabel) { player.next(); true },
                    CustomAccessibilityAction(previousLabel) { player.previousTrack(); true },
                )
            }
            .swipeTracks(sideways, player::next, player::previousTrack)
            .swipeVertical(upward) { if (it < 0) onOpen() }
            .combinedClickable(onLongClick = { menu = true }, onClick = onOpen),
    ) {
        Row(Modifier.height(if (place == null) 60.dp else 74.dp).padding(horizontal = Space.s3), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).clipToBounds()) {
                Row(Modifier.graphicsLayer { translationX = sideways.offset }, verticalAlignment = Alignment.CenterVertically) {
                    Cover(track.coverUrl, 44.dp, shape = RoundedCornerShape(14.dp))
                    Column(Modifier.weight(1f).padding(horizontal = Space.s3)) {
                        Marquee(track.title, color = fg, weight = FontWeight.SemiBold)
                        Ellipsis(track.artist, color = fg.copy(alpha = 0.7f))
                        if (place != null) PlaceLabel(place)
                    }
                }
            }
            IconBtn(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(if (fav) R.string.menu_favoriteRemove else R.string.menu_favoriteAdd), { player.toggleFavorite(track) }, tint = if (fav) p.accent else fg, size = 44.dp)
            PlayButton(if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (ui.isPlaying) R.string.player_pause else R.string.player_play), { player.toggle() }, size = 42.dp)
        }
        MiniProgress(player, ui.durationMs, p.accent, fg.copy(alpha = 0.16f))
    }
    if (menu) TrackMenu(track, { menu = false })
}

/** Línea fina de avance, sin tiempos. Aparte del resto: la posición cambia varias veces por segundo. */
@Composable
private fun MiniProgress(player: PlayerViewModel, durationMs: Long, color: Color, track: Color) {
    val pos by player.position.collectAsState()
    Canvas(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 5.dp).height(2.dp)) {
        val y = size.height / 2
        val done = if (durationMs > 0) (pos.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
        drawLine(track, Offset(0f, y), Offset(size.width, y), size.height, StrokeCap.Round)
        if (done > 0f) drawLine(color, Offset(0f, y), Offset(size.width * done, y), size.height, StrokeCap.Round)
    }
}
