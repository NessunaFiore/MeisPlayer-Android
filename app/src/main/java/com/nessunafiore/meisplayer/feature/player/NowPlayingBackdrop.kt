package com.nessunafiore.meisplayer.feature.player

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.ui.SoftBlur

/** Fondo del reproductor: la portada muy desenfocada sobre el color dominante, con velo oscuro. */
@Composable
fun NowPlayingBackdrop(coverUrl: String?, tint: Color?) {
    val p = Meis.palette
    val base = tint?.let { lerp(it, Color.Black, 0.35f) } ?: p.surfaceRaised
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(base, lerp(base, p.bg, 0.75f), p.bg)))) {
        Crossfade(coverUrl, label = "backdrop") { url ->
            if (url != null) AsyncImage(
                ImageRequest.Builder(LocalContext.current).data(url).size(SoftBlur.SIDE).transformations(SoftBlur()).build(),
                null, Modifier.fillMaxSize().alpha(0.55f), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.55f), p.bg))))
    }
}
