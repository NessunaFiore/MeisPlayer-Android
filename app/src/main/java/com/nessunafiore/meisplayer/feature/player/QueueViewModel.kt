package com.nessunafiore.meisplayer.feature.player

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.online.OnlineParty
import com.nessunafiore.meisplayer.online.OnlineState
import com.nessunafiore.meisplayer.party.PartyHost
import com.nessunafiore.meisplayer.party.PartyState
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.player.PlayerUi
import com.nessunafiore.meisplayer.player.Suggested

/** Decide qué cola se ve: la de este teléfono o, en una party online, la de todos. */
class QueueViewModel(private val player: PlayerConnection, home: PartyHost, private val online: OnlineParty) : ViewModel() {
    val ui = player.ui
    val suggested = player.suggested
    val home = home.state
    val room = online.state

    fun view(ui: PlayerUi, suggested: Suggested, home: PartyState, room: OnlineState): QueueView {
        val shared = room.takeIf { it.code != null }?.room
        return if (shared != null) RoomQueue(shared, ui.queue, online) else LocalQueue(ui, suggested, player, home)
    }
}

@Composable
fun queueViewModel() = graphViewModel { QueueViewModel(player, party, online) }
