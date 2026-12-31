package com.nessunafiore.meisplayer.feature.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.DragOrder
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.dragHandle
import com.nessunafiore.meisplayer.core.ui.dragged

/** Las filas de la cola, iguales en el reproductor y en la party: lo escuchado, la que suena, lo que sigue y las recomendaciones. */
@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.queueRows(view: QueueView, drag: DragOrder, onMore: (QueueEntry) -> Unit) {
    val byKey = view.entries.associateBy { it.key }
    val shown = drag.order?.takeIf { it.size == byKey.size && byKey.keys.containsAll(it) }?.mapNotNull(byKey::get) ?: view.entries
    itemsIndexed(shown, key = { _, entry -> entry.key }) { i, entry ->
        val held = drag.held == entry.key
        QueueRow(entry, i - view.playing, view, drag, { onMore(entry) }, (if (held) Modifier else Modifier.animateItemPlacement()).dragged(drag, entry.key), held)
    }
    if (view.suggested.isEmpty()) return
    item(key = "suggested") {
        Text(
            stringResource(R.string.queue_suggested), Modifier.fillMaxWidth().padding(top = Space.s5, bottom = Space.s2),
            color = Meis.palette.textMuted, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
        )
    }
    items(view.suggested, key = { it.key }) { entry ->
        SuggestedRow(entry, { view.playSuggested(entry) }, { onMore(entry) }, { view.removeSuggested(entry) })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SuggestedRow(entry: QueueEntry, onPlay: () -> Unit, onMore: () -> Unit, onRemove: () -> Unit) {
    val p = Meis.palette
    Row(Modifier.fillMaxWidth().height(60.dp).clip(Radius.md).combinedClickable(onLongClick = onMore, onClick = onPlay).padding(start = Space.s2), verticalAlignment = Alignment.CenterVertically) {
        Cover(entry.cover, 44.dp)
        Column(Modifier.weight(1f).padding(horizontal = Space.s3)) {
            Ellipsis(entry.title, color = p.text)
            Ellipsis(entry.artist, color = p.textMuted)
        }
        IconBtn(Icons.Rounded.MoreVert, stringResource(R.string.player_more), onMore, tint = p.textMuted, size = 36.dp, iconSize = 20.dp)
        IconBtn(Icons.Rounded.Close, stringResource(R.string.menu_remove), onRemove, tint = p.textMuted, size = 36.dp, iconSize = 18.dp)
    }
}

/** [turn]: cuánto le falta para sonar; 0 es la actual y las negativas ya sonaron. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QueueRow(entry: QueueEntry, turn: Int, view: QueueView, drag: DragOrder, onMore: () -> Unit, modifier: Modifier, held: Boolean) {
    val p = Meis.palette
    val current = turn == 0
    val color = if (current) p.onSelected else p.text
    Row(
        modifier.fillMaxWidth().alpha(if (turn < 0 && view.playing >= 0) 0.55f else 1f).height(60.dp).clip(Radius.md)
            .background(if (held) p.surfaceRaised else if (current) p.selected else Color.Transparent)
            .combinedClickable(onLongClick = onMore, onClick = { view.jump(entry) }),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (view.movable && turn > 0) Box(Modifier.size(40.dp, 60.dp).dragHandle(drag, entry.key), Alignment.Center) {
            Icon(Icons.Rounded.DragIndicator, stringResource(R.string.queue_drag), tint = p.textMuted, modifier = Modifier.size(22.dp))
        } else Box(Modifier.size(Space.s2))
        Cover(entry.cover, 44.dp)
        Column(Modifier.weight(1f).padding(horizontal = Space.s3)) {
            Ellipsis(entry.title, color = color, bold = current)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val name = entry.by?.name?.ifBlank { stringResource(R.string.party_nameless) }
                if (entry.by != null) Cover(entry.by.photo, 18.dp, shape = Radius.full)
                Ellipsis(listOfNotNull(name, entry.artist).filter { it.isNotBlank() }.joinToString(" · "), color = if (current) color.copy(alpha = 0.75f) else p.textMuted)
            }
        }
        IconBtn(Icons.Rounded.MoreVert, stringResource(R.string.player_more), onMore, tint = p.textMuted, size = 36.dp, iconSize = 20.dp)
        IconBtn(Icons.Rounded.Close, stringResource(R.string.menu_remove), { view.remove(entry) }, tint = p.textMuted, size = 36.dp, iconSize = 18.dp)
    }
}

/** Menú de una fila; si aquí no está la canción, solo se puede quitar. */
@Composable
fun QueueMenu(entry: QueueEntry, view: QueueView, onDismiss: () -> Unit) {
    val remove: () -> Unit = if (entry in view.suggested) { { view.removeSuggested(entry) } } else { { view.remove(entry) } }
    TrackMenu(entry.track ?: return onDismiss(), onDismiss, onRemove = remove)
}
