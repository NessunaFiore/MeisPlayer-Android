package com.nessunafiore.meisplayer.feature.party

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.online.Ask
import com.nessunafiore.meisplayer.online.OnlineParty
import com.nessunafiore.meisplayer.party.PartyHost
import kotlinx.coroutines.CancellationException

/** La party en casa y la online. */
class PartyViewModel(private val host: PartyHost, private val online: OnlineParty) : ViewModel() {
    val home = host.state
    val room = online.state
    val notices = online.notices

    /** Abre la party en casa; false si no hay red Wi-Fi. */
    suspend fun start(): Boolean =
        try { host.start(); true } catch (e: CancellationException) { throw e } catch (_: Exception) { false }
    fun stop() = host.stop()

    fun ask(ask: Ask) = online.ask(ask)
    fun leave() = online.leave()
}

@Composable
fun partyViewModel() = graphViewModel { PartyViewModel(party, online) }
