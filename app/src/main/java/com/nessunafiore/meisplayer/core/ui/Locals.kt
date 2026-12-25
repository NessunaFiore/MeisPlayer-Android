package com.nessunafiore.meisplayer.core.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.nessunafiore.meisplayer.AppGraph

val LocalGraph = staticCompositionLocalOf<AppGraph> { error("AppGraph no disponible") }

/** Muestra un aviso breve (snackbar). */
val LocalToast = staticCompositionLocalOf<(String) -> Unit> { {} }
