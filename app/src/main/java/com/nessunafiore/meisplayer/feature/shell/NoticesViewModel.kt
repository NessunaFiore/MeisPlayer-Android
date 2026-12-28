package com.nessunafiore.meisplayer.feature.shell

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.player.ConnectionWatch
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.streaming.InnerTubeClient
import com.nessunafiore.meisplayer.streaming.StreamResolver

/** Por qué no carga una canción, para avisar. */
class NoticesViewModel(resolver: StreamResolver, watch: ConnectionWatch, player: PlayerConnection, private val innerTube: InnerTubeClient) : ViewModel() {
    val failures = resolver.failures
    val connection = watch.state
    val ui = player.ui

    fun hasSession() = innerTube.hasSession()
}

@Composable
fun noticesViewModel() = graphViewModel { NoticesViewModel(resolver, connection, player, innerTube) }
