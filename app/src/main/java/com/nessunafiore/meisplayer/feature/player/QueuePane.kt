package com.nessunafiore.meisplayer.feature.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.rememberDragOrder

/** Cola de reproducción: saltar, ordenar arrastrando, quitar y vaciar. En una party online es la de todos. */
@Composable
fun QueuePane(modifier: Modifier = Modifier.fillMaxSize()) {
    val g = LocalGraph.current
    val online by g.online.state.collectAsState()
    val view = queueView(g)
    var menu by remember { mutableStateOf<QueueEntry?>(null) }
    val list = rememberLazyListState()
    val drag = rememberDragOrder(list, view.entries.map { it.key }, view::move)
    if (view.entries.isEmpty()) { EmptyState(stringResource(R.string.queue_empty), modifier = modifier); return }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s2), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.player_queue), color = Meis.palette.text, modifier = Modifier.weight(1f))
            // La de todos no se vacía desde aquí.
            if (online.code == null) PillButton(stringResource(R.string.queue_clear), { g.player.clearQueue() })
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.s2), state = list) { queueRows(view, drag) { menu = it } }
    }
    menu?.let { QueueMenu(it, view) { menu = null } }
}
