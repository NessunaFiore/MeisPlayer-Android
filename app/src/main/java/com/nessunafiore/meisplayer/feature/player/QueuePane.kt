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
import androidx.compose.runtime.LaunchedEffect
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
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.rememberDragOrder
import com.nessunafiore.meisplayer.feature.party.partyViewModel

/** Cola de reproducción: saltar, ordenar arrastrando, quitar y vaciar. En una party online es la de todos. */
@Composable
fun QueuePane(modifier: Modifier = Modifier.fillMaxSize()) {
    val player = playerViewModel()
    val rooms = partyViewModel()
    val online by rooms.room.collectAsState()
    val view = queueView()
    var menu by remember { mutableStateOf<QueueEntry?>(null) }
    // Se abre en la que suena, con la anterior asomando, y la sigue al cambiar.
    val top = (view.playing - 1).coerceAtLeast(0)
    val list = rememberLazyListState(top)
    val drag = rememberDragOrder(list, view.entries.map { it.key }, view.playing + 1, view::move)
    LaunchedEffect(view.entries.getOrNull(view.playing)?.key) { if (drag.held == null && view.entries.isNotEmpty()) list.animateScrollToItem(top) }
    if (view.entries.isEmpty()) { EmptyState(stringResource(R.string.queue_empty), modifier = modifier); return }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s2), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.player_queue), color = Meis.palette.text, modifier = Modifier.weight(1f))
            // La de todos no se vacía desde aquí.
            if (online.code == null) PillButton(stringResource(R.string.queue_clear), { player.clearQueue() })
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.s2), state = list) { queueRows(view, drag) { menu = it } }
    }
    menu?.let { QueueMenu(it, view) { menu = null } }
}
