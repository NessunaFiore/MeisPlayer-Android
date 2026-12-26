package com.nessunafiore.meisplayer.feature.party

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Chip
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.QrImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Party en casa (QR, invitados y cola) o party online. Al cerrar la hoja la party sigue. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartySheet(onDismiss: () -> Unit) {
    val g = LocalGraph.current
    val party by g.party.state.collectAsState()
    val ui by g.player.ui.collectAsState()
    val p = Meis.palette
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    val url = party.url
    val room by g.online.state.collectAsState()
    var far by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = p.surfaceRaised, shape = Radius.lg) {
        LazyColumn(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Space.s5).padding(bottom = Space.s5),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s3),
        ) {
            item { Text(stringResource(R.string.party_title), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, color = p.text) }
            if (room.code != null) { onlineRoom(room, g.online); return@LazyColumn }
            if (url == null) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                        Chip(stringResource(R.string.online_home), !far, { far = false })
                        Chip(stringResource(R.string.online_title), far, { far = true })
                    }
                }
                if (far) { item { OnlineStart() }; return@LazyColumn }
                item { Text(stringResource(R.string.party_intro), color = p.textMuted) }
                if (failed) item { Text(stringResource(R.string.party_noWifi), color = p.danger) }
                item {
                    PillButton(stringResource(R.string.party_start), {
                        scope.launch { failed = try { g.party.start(); false } catch (e: CancellationException) { throw e } catch (_: Exception) { true } }
                    }, primary = true)
                }
                return@LazyColumn
            }
            item { QrImage(url, stringResource(R.string.party_qr), 260.dp) }
            item { Text(stringResource(R.string.party_scan), color = p.textMuted, textAlign = TextAlign.Center) }
            item { SelectionContainer { Text(url, color = p.textMuted, style = MaterialTheme.typography.bodySmall) } }
            item {
                val nameless = stringResource(R.string.party_nameless)
                Column(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.party_guests, party.guests.size), style = MaterialTheme.typography.titleMedium, color = p.text)
                    Text(if (party.guests.isEmpty()) stringResource(R.string.party_nobody) else party.guests.joinToString { it.ifEmpty { nameless } }, color = p.textMuted)
                }
            }
            item { PillButton(stringResource(R.string.party_stop), { g.party.stop() }) }
            if (ui.next.isNotEmpty()) item { Text(stringResource(R.string.link_upcoming), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, color = p.text) }
            itemsIndexed(ui.next.take(60)) { i, index ->
                val track = ui.queue.getOrNull(index) ?: return@itemsIndexed
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cover(track.coverUrl, 44.dp)
                    Column(Modifier.weight(1f).padding(horizontal = Space.s3)) {
                        Ellipsis(track.title, color = p.text)
                        Ellipsis(listOfNotNull(track.artist, party.by[track.id]).filter { it.isNotBlank() }.joinToString(" · "), color = p.textMuted)
                    }
                    if (!ui.shuffle) {
                        IconBtn(Icons.Rounded.ArrowUpward, stringResource(R.string.menu_moveUp), { g.player.move(index, index - 1) }, tint = p.textMuted, size = 36.dp, iconSize = 18.dp, enabled = i > 0)
                        IconBtn(Icons.Rounded.ArrowDownward, stringResource(R.string.menu_moveDown), { g.player.move(index, index + 1) }, tint = p.textMuted, size = 36.dp, iconSize = 18.dp, enabled = i < ui.next.lastIndex)
                    }
                    IconBtn(Icons.Rounded.Close, stringResource(R.string.menu_remove), { g.player.removeAt(index) }, tint = p.textMuted, size = 36.dp, iconSize = 18.dp)
                }
            }
        }
    }
}
