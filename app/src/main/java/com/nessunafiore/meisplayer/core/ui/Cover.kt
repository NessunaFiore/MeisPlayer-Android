package com.nessunafiore.meisplayer.core.ui

import androidx.compose.ui.graphics.vector.ImageVector
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import androidx.core.graphics.drawable.toBitmap
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Portada; mientras carga, o si no hay imagen, [icon] sobre un color liso. */
@Composable
fun Cover(url: String?, size: Dp, modifier: Modifier = Modifier, shape: Shape = Radius.md, icon: ImageVector = Icons.Rounded.MusicNote) =
    CoverArt(url, size * 0.4f, modifier.size(size).clip(shape), icon)

/** La misma portada del tamaño que diga [modifier], recortada para no deformarse. */
@Composable
fun CoverArt(url: String?, iconSize: Dp, modifier: Modifier, icon: ImageVector = Icons.Rounded.MusicNote) {
    val p = Meis.palette
    Box(modifier.background(lerp(p.surfaceRaised, p.accent, 0.14f)), contentAlignment = Alignment.Center) {
        // Un icono propio dice qué es; la nota solo ocupa el hueco.
        Icon(icon, null, tint = if (icon == Icons.Rounded.MusicNote) p.textMuted else p.accent, modifier = Modifier.size(iconSize))
        if (url != null) AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(true).build(),
            contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Colores ya calculados: cada portada se mira una sola vez. */
private val TINTS = LruCache<String, Color>(300)

/** Color mayoritario de la portada (equivalente al color dinámico/tint del escritorio), o null mientras carga. */
@Composable
fun rememberCoverTint(url: String?): Color? {
    val context = LocalContext.current
    var tint by remember(url) { mutableStateOf(url?.let(TINTS::get)) }
    LaunchedEffect(url) {
        if (url == null || tint != null) return@LaunchedEffect
        tint = withContext(Dispatchers.IO) {
            runCatching {
                val res = context.imageLoader.execute(ImageRequest.Builder(context).data(url).size(96).allowHardware(false).build())
                val bmp = (res as? SuccessResult)?.drawable?.toBitmap() ?: return@runCatching null
                val sw = Palette.from(bmp).generate().let { it.vibrantSwatch ?: it.dominantSwatch }
                sw?.let { Color(it.rgb) }
            }.getOrNull()
        }?.also { TINTS.put(url, it) }
    }
    return tint
}
