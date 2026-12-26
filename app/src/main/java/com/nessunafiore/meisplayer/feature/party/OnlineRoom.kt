package com.nessunafiore.meisplayer.feature.party

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.QrImage
import com.nessunafiore.meisplayer.online.Ask
import com.nessunafiore.meisplayer.online.Member
import com.nessunafiore.meisplayer.online.OnlineParty
import com.nessunafiore.meisplayer.online.OnlineState
import com.nessunafiore.meisplayer.online.RoomState

/** La sala: el código, la gente, lo que suena y la cola con quién puso cada canción. */
fun LazyListScope.onlineRoom(state: OnlineState, online: OnlineParty) {
    val code = state.code ?: return
    val room = state.room
    item { Invite(code, state.connected) }
    if (room == null) return
    item { Now(room, online) }
    item { People(state, room, online) }
    itemsIndexed(room.queue, key = { _, item -> item.id }) { i, item ->
        val p = Meis.palette
        Row(
            Modifier.fillMaxWidth().clip(Radius.md).background(if (item.id == room.current) p.selected else Color.Transparent).clickable { online.ask(Ask.Jump(item.id)) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cover(item.track.coverUrl, 44.dp)
            Column(Modifier.weight(1f).padding(horizontal = Space.s3)) {
                Ellipsis(item.track.title, color = p.text)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Cover(item.by.photo, 18.dp, shape = Radius.full)
                    Ellipsis(listOf(nameOf(item.by), item.track.artist).filter { it.isNotBlank() }.joinToString(" · "), color = p.textMuted)
                }
            }
            IconBtn(Icons.Rounded.ArrowUpward, stringResource(R.string.menu_moveUp), { online.ask(Ask.Move(item.id, room.queue[i - 1].id)) }, tint = p.textMuted, size = 36.dp, iconSize = 18.dp, enabled = i > 0)
            IconBtn(Icons.Rounded.ArrowDownward, stringResource(R.string.menu_moveDown), { online.ask(Ask.Move(item.id, room.queue.getOrNull(i + 2)?.id)) }, tint = p.textMuted, size = 36.dp, iconSize = 18.dp, enabled = i < room.queue.lastIndex)
            IconBtn(Icons.Rounded.Close, stringResource(R.string.menu_remove), { online.ask(Ask.Remove(item.id)) }, tint = p.textMuted, size = 36.dp, iconSize = 18.dp)
        }
    }
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            PillButton(stringResource(R.string.online_leave), online::leave)
            if (state.host) PillButton(stringResource(R.string.online_close), { online.ask(Ask.Close()) })
        }
    }
}

@Composable
private fun nameOf(who: Member) = who.name.ifBlank { stringResource(R.string.party_nameless) }

@Composable
private fun Invite(code: String, connected: Boolean) {
    val p = Meis.palette
    val context = LocalContext.current
    val shown = "${code.take(4)}-${code.drop(4)}"
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s2)) {
        QrImage(OnlineParty.qr(code), stringResource(R.string.online_code), 200.dp)
        SelectionContainer { Text(shown, style = MaterialTheme.typography.headlineSmall, color = p.text) }
        Text(stringResource(R.string.online_invite), color = p.textMuted, textAlign = TextAlign.Center)
        PillButton(stringResource(R.string.online_share), {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "MeisPlayer Party: $shown")
            runCatching { context.startActivity(Intent.createChooser(send, null)) }
        }, icon = Icons.Rounded.Share)
        if (!connected) Text(stringResource(R.string.online_reconnecting), color = p.textMuted)
    }
}

@Composable
private fun Now(room: RoomState, online: OnlineParty) {
    val p = Meis.palette
    val item = room.queue.firstOrNull { it.id == room.current }
    if (item == null) { Text(stringResource(R.string.online_empty), color = p.textMuted); return }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Cover(item.track.coverUrl, 56.dp)
        Column(Modifier.weight(1f).padding(horizontal = Space.s3)) {
            Ellipsis(item.track.title, color = p.text, bold = true)
            Ellipsis(item.track.artist, color = p.textMuted)
        }
        IconBtn(Icons.Rounded.SkipPrevious, stringResource(R.string.player_previous), { online.ask(Ask.Previous(item.id)) })
        IconBtn(
            if (room.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (room.playing) R.string.player_pause else R.string.player_play),
            { online.ask(if (room.playing) Ask.Pause(null) else Ask.Play()) }, tint = p.accent,
        )
        IconBtn(Icons.Rounded.SkipNext, stringResource(R.string.player_next), { online.ask(Ask.Next(item.id)) })
    }
}

@Composable
private fun People(state: OnlineState, room: RoomState, online: OnlineParty) {
    val p = Meis.palette
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s2)) {
        Text(stringResource(if (room.everywhere) R.string.online_modeAll else R.string.online_modeOne), style = MaterialTheme.typography.titleMedium, color = p.text)
        if (state.host) PillButton(stringResource(if (room.everywhere) R.string.online_useOne else R.string.online_useAll), { online.ask(Ask.Mode(!room.everywhere, null)) })
        for (who in room.members) {
            val sounds = !room.everywhere && room.player == who.id
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                Cover(who.photo, 28.dp, shape = Radius.full)
                Ellipsis(if (who.id == state.me) stringResource(R.string.online_you, nameOf(who)) else nameOf(who), Modifier.weight(1f), color = p.text)
                if (sounds) Text(stringResource(R.string.online_sounds), color = p.accent)
                else if (!room.everywhere && state.host) PillButton(stringResource(R.string.online_playThere), { online.ask(Ask.Mode(false, who.id)) })
            }
        }
    }
}
