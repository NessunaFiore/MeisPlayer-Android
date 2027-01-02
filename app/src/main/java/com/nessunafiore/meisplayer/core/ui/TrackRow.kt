package com.nessunafiore.meisplayer.core.ui

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Sizes
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.util.formatDuration
import com.nessunafiore.meisplayer.model.Track

/** Fila de canción: portada, título, artista, duración y menú (también al mantener presionada). La que suena se marca como "seleccionada". */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track, onClick: () -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier,
    current: Boolean = false, showDuration: Boolean = true, favorite: Boolean = false, onFavorite: (() -> Unit)? = null, number: Int? = null,
) {
    val p = Meis.palette
    Row(
        modifier.fillMaxWidth().height(64.dp).padding(horizontal = Space.s2).clip(Radius.md)
            .background(if (current) p.selected else androidx.compose.ui.graphics.Color.Transparent)
            .combinedClickable(onLongClick = onMore, onClick = onClick).padding(horizontal = Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (number != null) Text("$number", Modifier.width(28.dp), style = MaterialTheme.typography.bodyMedium, color = if (current) p.onSelected else p.textMuted)
        Cover(track.coverUrl, 52.dp, shape = Radius.md)
        Column(Modifier.weight(1f).padding(horizontal = Space.s3)) {
            if (current) Marquee(track.title, color = p.onSelected, weight = FontWeight.SemiBold) else Ellipsis(track.title, color = p.text, bold = true)
            Ellipsis(track.artist.ifBlank { track.album }, color = if (current) p.onSelected.copy(alpha = 0.75f) else p.textMuted)
        }
        if (current) PlayingBars(p.accent, Modifier.padding(horizontal = Space.s1))
        if (showDuration && track.durationMs > 0) {
            Text(formatDuration(track.durationMs), style = MaterialTheme.typography.bodySmall, color = p.textMuted, modifier = Modifier.padding(start = Space.s2))
        }
        if (onFavorite != null) IconBtn(
            if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(if (favorite) R.string.menu_favoriteRemove else R.string.menu_favoriteAdd), onFavorite,
            tint = if (favorite) p.accent else p.textMuted, size = 36.dp, iconSize = 20.dp,
        )
        IconBtn(Icons.Rounded.MoreVert, stringResource(R.string.player_more), onMore, tint = p.textMuted, size = 36.dp, iconSize = 20.dp)
    }
}
