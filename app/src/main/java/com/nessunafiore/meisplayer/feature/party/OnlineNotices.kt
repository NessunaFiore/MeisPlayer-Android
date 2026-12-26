package com.nessunafiore.meisplayer.feature.party

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.online.OnlineNotice

/** Avisos de la sala, aunque la hoja de la party esté cerrada. */
@Composable
fun OnlineNotices(toast: (String) -> Unit) {
    val online = LocalGraph.current.online
    val texts = OnlineNotice.entries.associateWith {
        stringResource(
            when (it) {
                OnlineNotice.ADDED -> R.string.online_added
                OnlineNotice.DUP -> R.string.online_dup
                OnlineNotice.QUEUE_FULL -> R.string.online_queueFull
                OnlineNotice.FAST -> R.string.online_fast
                OnlineNotice.REFUSED -> R.string.online_refused
                OnlineNotice.OVER -> R.string.online_over
                OnlineNotice.FULL -> R.string.online_full
                OnlineNotice.LOST -> R.string.online_lost
            },
        )
    }
    LaunchedEffect(texts) { online.notices.collect { toast(texts.getValue(it)) } }
}
