package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.dragHandle
import com.nessunafiore.meisplayer.core.ui.dragged
import com.nessunafiore.meisplayer.core.ui.rememberDragOrder
import com.nessunafiore.meisplayer.feature.shell.Tab
import com.nessunafiore.meisplayer.feature.shell.orderedTabs

/** Menú de navegación: ordenar arrastrando, ocultar y restaurar. La barra de abajo cambia al momento. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NavigationSection() {
    val prefs = settingsViewModel()
    val s by prefs.state.collectAsState()
    val p = Meis.palette
    val keys = orderedTabs(s.navOrder).map { it.name }
    val move: (String, Int) -> Unit = { key, to -> prefs.update { it.copy(navOrder = (keys - key).toMutableList().apply { add(to, key) }) } }
    val list = rememberLazyListState()
    val drag = rememberDragOrder(list, keys, fixed = 0, onMove = move)
    val up = stringResource(R.string.settings_moveUp)
    val down = stringResource(R.string.settings_moveDown)
    LazyColumn(
        Modifier.fillMaxSize(), list, contentPadding = PaddingValues(start = Space.s4, end = Space.s4, top = Space.s2, bottom = Space.s6),
        verticalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        item { Text(stringResource(R.string.settings_navigationHint), color = p.textMuted, modifier = Modifier.padding(bottom = Space.s2)) }
        items((drag.order ?: keys).map(Tab::valueOf), key = { it.name }) { tab ->
            val held = drag.held == tab.name
            val at = keys.indexOf(tab.name)
            Row(
                (if (held) Modifier else Modifier.animateItemPlacement()).dragged(drag, tab.name).fillMaxWidth().height(60.dp).clip(Radius.lg)
                    .background(if (held) p.surfaceRaised else p.surface).border(1.dp, p.border, Radius.lg).padding(end = Space.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Con TalkBack no se arrastra: se sube y se baja con acciones.
                Box(
                    Modifier.size(48.dp, 60.dp).dragHandle(drag, tab.name).semantics {
                        customActions = listOfNotNull(
                            if (at > 0) CustomAccessibilityAction(up) { move(tab.name, at - 1); true } else null,
                            if (at < keys.lastIndex) CustomAccessibilityAction(down) { move(tab.name, at + 1); true } else null,
                        )
                    },
                    Alignment.Center,
                ) { Icon(Icons.Rounded.DragIndicator, stringResource(R.string.queue_drag), tint = p.textMuted, modifier = Modifier.size(22.dp)) }
                Icon(tab.icon, null, tint = p.accent, modifier = Modifier.padding(end = Space.s3).size(22.dp))
                if (tab.fixed) Column(Modifier.weight(1f)) {
                    Text(stringResource(tab.label), color = p.text)
                    Text(stringResource(R.string.settings_navigationFixed), color = p.textMuted, style = MaterialTheme.typography.bodySmall)
                } else Box(Modifier.weight(1f)) {
                    ToggleRow(stringResource(tab.label), tab.name !in s.navHidden) { on -> prefs.update { it.copy(navHidden = if (on) it.navHidden - tab.name else it.navHidden + tab.name) } }
                }
            }
        }
        item {
            PillButton(
                stringResource(R.string.settings_restore), { prefs.update { it.copy(navOrder = emptyList(), navHidden = emptySet()) } },
                Modifier.padding(top = Space.s2), icon = Icons.Rounded.Restore, enabled = s.navHidden.isNotEmpty() || keys != Tab.entries.map { it.name },
            )
        }
    }
}
