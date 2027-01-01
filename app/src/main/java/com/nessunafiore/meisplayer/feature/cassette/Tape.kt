package com.nessunafiore.meisplayer.feature.cassette

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Proporciones del casete, medidas sobre su imagen. */
object TapeShape {
    const val RATIO = 594f / 940f
    private const val EMPTY = 105f
    const val FULL = 212f

    /** Radio de la cinta enrollada cuando queda [share] de ella (de 0 a 1): crece según la superficie, no en línea recta. */
    fun radius(share: Float) = sqrt(EMPTY * EMPTY + (FULL * FULL - EMPTY * EMPTY) * share.coerceIn(0f, 1f))
}

/** Un casete con la portada en la etiqueta y el título escrito a mano. [progress] y [angle] solo redibujan, sin recomponer. */
@Composable
fun Tape(cover: String?, title: String, artist: String, width: Dp, modifier: Modifier = Modifier, progress: () -> Float = { 0f }, angle: () -> Float = { 0f }) {
    val art = LocalArt.current
    val height = width * TapeShape.RATIO
    Box(modifier.size(width, height)) {
        Box(
            Modifier.offset(width * 0.083f, height * 0.068f).size(width * 0.834f, height * 0.656f)
                .clip(RoundedCornerShape(width * 0.01f)).background(Brush.verticalGradient(listOf(Color(0xFFB7A588), Color(0xFF8C7A60)))),
        ) {
            if (cover != null) LabelCover(cover, width * 0.834f, Modifier.fillMaxWidth().fillMaxHeight(0.828f))
            Strip(art.paper, title, artist, width, Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.174f))
        }
        Canvas(Modifier.fillMaxSize()) {
            reels(art.reel, progress(), angle())
            drawImage(art.body, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
            for (left in HUBS) {
                val side = size.width * 0.0979f
                val at = Offset(size.width * left, size.height * 0.3788f)
                rotate(angle(), at + Offset(side / 2, side / 2)) { image(art.hub, at, side) }
            }
        }
    }
}

@Composable
private fun LabelCover(url: String, width: Dp, modifier: Modifier) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { width.roundToPx() }
    val request = remember(url, px) {
        ImageRequest.Builder(context).data(url).size(px).transformations(LabelCrop()).networkCachePolicy(CachePolicy.DISABLED).crossfade(true).build()
    }
    AsyncImage(request, null, modifier, contentScale = ContentScale.Crop)
}

/** Franja de papel: el título a la izquierda y el artista a la derecha. */
@Composable
private fun Strip(paper: ImageBitmap, title: String, artist: String, width: Dp, modifier: Modifier) {
    val (big, small) = with(LocalDensity.current) { (width * 0.062f).toSp() to (width * 0.05f).toSp() }
    Row(
        modifier.drawBehind {
            drawImage(paper, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
            val thick = size.width * 0.0042f
            for (y in listOf(0.12f, 0.88f)) drawLine(Color(0xFFB8484F), Offset(size.width * 0.024f, size.height * y), Offset(size.width * 0.976f, size.height * y), thick)
        }.padding(horizontal = width * 0.03f),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(width * 0.03f),
    ) {
        Text(title, Modifier.weight(1f), color = Deck.writing, fontFamily = Deck.handwriting, fontWeight = FontWeight.Bold, fontSize = big, lineHeight = big, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(artist, Modifier.widthIn(max = width * 0.38f), color = Deck.writing, fontFamily = Deck.handwriting, fontSize = small, lineHeight = small, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val HUBS = listOf(0.25f, 0.652f)

/** La cinta vista por la ventanita: se vacía el carrete izquierdo y se llena el derecho. */
private fun DrawScope.reels(reel: ImageBitmap, progress: Float, angle: Float) {
    val at = Offset(size.width * 0.387f, size.height * 0.378f)
    val area = Size(size.width * 0.226f, size.height * 0.154f)
    val unit = area.width / 211f
    clipRect(at.x, at.y, at.x + area.width, at.y + area.height) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFFA39D92), Color(0xFF77726A)), at.y, at.y + area.height), at, area)
        for ((x, share) in listOf(-83f to 1 - progress, 295f to progress)) {
            val center = at + Offset(x * unit, 46f * unit)
            val edge = Path().apply { addOval(Rect(center, TapeShape.radius(share) * unit)) }
            val full = TapeShape.FULL * unit
            // La imagen no cambia de tamaño: solo se ve más o menos de ella.
            clipPath(edge) { rotate(angle, center) { image(reel, center - Offset(full, full), 2 * full) } }
        }
    }
}

private fun DrawScope.image(image: ImageBitmap, at: Offset, side: Float) =
    drawImage(image, dstOffset = IntOffset(at.x.roundToInt(), at.y.roundToInt()), dstSize = IntSize(side.roundToInt(), side.roundToInt()))

/** Giro de los carretes en grados por segundo; parado no gasta nada. */
@Composable
fun rememberSpin(speed: Float): FloatState {
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(speed) {
        if (speed == 0f) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now -> angle.floatValue = (angle.floatValue + speed * (now - last) / 1e9f) % 360f; last = now }
    }
    return angle
}
