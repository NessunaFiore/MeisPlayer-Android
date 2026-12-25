package com.nessunafiore.meisplayer.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.nessunafiore.meisplayer.core.theme.Meis

/** Deslizar hacia abajo desde arriba del todo para actualizar. [onRefresh] termina cuando ya hay datos (o falló). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullRefresh(onRefresh: suspend () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberPullToRefreshState()
    if (state.isRefreshing) LaunchedEffect(Unit) {
        try { onRefresh() } finally { state.endRefresh() }
    }
    Box(modifier.fillMaxSize().clipToBounds().nestedScroll(state.nestedScrollConnection)) {
        content()
        PullToRefreshContainer(
            state,
            // En reposo queda invisible: su sombra asomaría por el borde.
            Modifier.align(Alignment.TopCenter).graphicsLayer { alpha = if (state.isRefreshing) 1f else state.progress.coerceIn(0f, 1f) },
            containerColor = Meis.palette.surfaceRaised, contentColor = Meis.palette.accent,
        )
    }
}
