package com.nessunafiore.meisplayer.feature.explore

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Sizes
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Bone
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.PlayingBars
import com.nessunafiore.meisplayer.core.ui.TextBone
import com.nessunafiore.meisplayer.core.ui.skeleton
import com.nessunafiore.meisplayer.model.Track

/** Canciones de cada grupo. */
private const val EACH = 5
/** Lo que asoma del grupo siguiente. */
private val Peek = 40.dp

/** Canciones en grupos de cinco; se pasa de uno a otro deslizando a los lados. Tocar una la reproduce. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickPicks(tracks: List<Track>, current: String?, onPlay: (Int) -> Unit, onMore: (Track) -> Unit) {
    val pages = (tracks.size + EACH - 1) / EACH
    val pager = rememberPagerState { pages }
    HorizontalPager(
        pager, contentPadding = PaddingValues(start = Space.s2, end = if (pages > 1) Peek else Space.s2), pageSpacing = Space.s1, verticalAlignment = Alignment.Top,
        // Los dos grupos a la vez: así el alto es siempre el del mayor.
        beyondBoundsPageCount = 1,
    ) { page ->
        Column {
            for (i in page * EACH until minOf((page + 1) * EACH, tracks.size)) QuickRow(tracks[i], tracks[i].id == current, { onPlay(i) }) { onMore(tracks[i]) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickRow(track: Track, current: Boolean, onClick: () -> Unit, onMore: () -> Unit) {
    val p = Meis.palette
    Row(
        Modifier.fillMaxWidth().height(Sizes.row).clip(Radius.md).background(if (current) p.selected else Color.Transparent)
            .combinedClickable(onLongClick = onMore, onClick = onClick).padding(horizontal = Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(track.coverUrl, Sizes.coverSm)
        Column(Modifier.weight(1f).padding(horizontal = Space.s3)) {
            Ellipsis(track.title, color = if (current) p.onSelected else p.text, bold = true)
            Ellipsis(track.artist, color = if (current) p.onSelected.copy(alpha = 0.75f) else p.textMuted)
        }
        if (current) PlayingBars(p.accent)
        IconBtn(Icons.Rounded.MoreVert, stringResource(R.string.player_more), onMore, tint = p.textMuted, iconSize = 20.dp)
    }
}

/** Silueta del primer grupo, con su título. */
@Composable
fun QuickPicksSkeleton() {
    Column(Modifier.skeleton()) {
        TextBone(150.dp, MaterialTheme.typography.titleLarge, Modifier.padding(start = Space.s4, top = Space.s5, bottom = Space.s2))
        repeat(EACH) { i ->
            Row(Modifier.fillMaxWidth().height(Sizes.row).padding(horizontal = Space.s4), verticalAlignment = Alignment.CenterVertically) {
                Bone(Modifier.size(Sizes.coverSm), Radius.md)
                Column(Modifier.weight(1f).padding(horizontal = Space.s3), verticalArrangement = Arrangement.spacedBy(Space.s2)) {
                    Bone(Modifier.fillMaxWidth(if (i % 2 == 0) 0.7f else 0.55f).height(12.dp))
                    Bone(Modifier.fillMaxWidth(0.4f).height(10.dp))
                }
            }
        }
    }
}
