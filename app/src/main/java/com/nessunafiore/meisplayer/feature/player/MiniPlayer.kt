package com.nessunafiore.meisplayer.feature.player

import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PlayButton
import com.nessunafiore.meisplayer.core.ui.rememberCoverTint

/** Mini reproductor flotante: tarjeta redondeada teñida con la portada, con favorito, anterior, play/pausa y siguiente. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MiniPlayer(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGraph.current
    val ui by g.player.ui.collectAsState()
    val pos by g.player.position.collectAsState()
    val favorites by g.library.favorites.collectAsState()
    val settings by g.settings.state.collectAsState()
    val track = ui.current ?: return
    var menu by remember { mutableStateOf(false) }
    val p = Meis.palette
    val raw = rememberCoverTint(track.coverUrl)
    val base by animateColorAsState(
        if (raw != null && settings.tintPlayer) lerp(raw, Color.Black, 0.4f) else p.surfaceRaised, label = "mini",
    )
    val shape = RoundedCornerShape(26.dp)
    val fg = if (raw != null && settings.tintPlayer) Color.White else p.text
    val fav = track.id in favorites
    Column(
        modifier.fillMaxWidth().padding(horizontal = Space.s4).shadow(16.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape).background(Brush.horizontalGradient(listOf(base, lerp(base, p.bg, 0.5f)))).border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .combinedClickable(onLongClick = { menu = true }, onClick = onOpen),
    ) {
        Row(Modifier.height(68.dp).padding(horizontal = Space.s3), verticalAlignment = Alignment.CenterVertically) {
            Cover(track.coverUrl, 44.dp, shape = RoundedCornerShape(14.dp))
            Column(Modifier.weight(1f).padding(horizontal = Space.s2)) {
                Ellipsis(track.title, color = fg, bold = true)
                Ellipsis(track.artist, color = fg.copy(alpha = 0.7f))
            }
            IconBtn(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(R.string.menu_favorite), { g.library.toggleFavorite(track) }, tint = if (fav) p.accent else fg, size = 34.dp, iconSize = 20.dp)
            IconBtn(Icons.Rounded.SkipPrevious, stringResource(R.string.player_previous), { g.player.previousTrack() }, tint = fg, size = 36.dp)
            PlayButton(if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (ui.isPlaying) R.string.player_pause else R.string.player_play), { g.player.toggle() }, size = 42.dp)
            IconBtn(Icons.Rounded.SkipNext, stringResource(R.string.player_next), { g.player.next() }, tint = fg, size = 36.dp)
        }
        LinearProgressIndicator(
            progress = { if (ui.durationMs > 0) (pos.toFloat() / ui.durationMs).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(3.dp).padding(horizontal = Space.s4),
            color = p.accent, trackColor = fg.copy(alpha = 0.2f),
        )
        Box(Modifier.height(Space.s2))
    }
    if (menu) TrackMenu(track, { menu = false })
}
