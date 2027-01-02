package com.nessunafiore.meisplayer.feature.skins

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.nessunafiore.meisplayer.core.ui.activity

/** Iconos del sistema oscuros o claros según el fondo; con null, los de abajo no se tocan; al salir quedan como estaban. */
@Composable
fun ScreenBars(darkTop: Boolean, darkBottom: Boolean?) {
    val view = LocalView.current
    val window = LocalContext.current.activity().window
    DisposableEffect(view, darkTop, darkBottom) {
        val bars = WindowCompat.getInsetsController(window, view)
        val status = bars.isAppearanceLightStatusBars
        val navigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = darkTop
        if (darkBottom != null) bars.isAppearanceLightNavigationBars = darkBottom
        onDispose { bars.isAppearanceLightStatusBars = status; bars.isAppearanceLightNavigationBars = navigation }
    }
}
