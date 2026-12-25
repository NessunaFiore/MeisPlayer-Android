package com.nessunafiore.meisplayer.feature.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.TrackRow
import com.nessunafiore.meisplayer.core.theme.Meis

/** Cola de reproducción: saltar, subir, bajar, quitar y vaciar. El servicio es el dueño de la cola. */
@Composable
fun QueuePane(modifier: Modifier = Modifier.fillMaxSize()) {
    val g = LocalGraph.current
    val ui by g.player.ui.collectAsState()
    var menu by remember { mutableStateOf<Int?>(null) }
    val state = rememberLazyListState()
    LaunchedEffect(ui.index) { if (ui.index > 0) state.scrollToItem(ui.index - 1) }
    if (ui.queue.isEmpty()) { EmptyState(stringResource(R.string.queue_empty), modifier = modifier); return }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s2), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Text(stringResource(R.string.player_queue), color = Meis.palette.text, modifier = Modifier.weight(1f))
            PillButton(stringResource(R.string.queue_clear), { g.player.clearQueue() })
        }
        LazyColumn(Modifier.fillMaxSize(), state = state) {
            itemsIndexed(ui.queue, key = { i, t -> "$i:${t.id}" }) { i, t ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrackRow(t, onClick = { g.player.jumpTo(i) }, onMore = { menu = i }, current = i == ui.index, modifier = Modifier.weight(1f), showDuration = false)
                    IconBtn(Icons.Rounded.ArrowUpward, stringResource(R.string.menu_moveUp), { if (i > 0) g.player.move(i, i - 1) }, size = 32.dp, iconSize = 18.dp, tint = Meis.palette.textMuted)
                    IconBtn(Icons.Rounded.ArrowDownward, stringResource(R.string.menu_moveDown), { if (i < ui.queue.lastIndex) g.player.move(i, i + 1) }, size = 32.dp, iconSize = 18.dp, tint = Meis.palette.textMuted)
                }
            }
        }
    }
    menu?.let { i -> ui.queue.getOrNull(i)?.let { TrackMenu(it, { menu = null }, queueIndex = i) } }
}
