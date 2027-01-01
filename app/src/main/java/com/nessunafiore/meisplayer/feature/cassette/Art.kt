package com.nessunafiore.meisplayer.feature.cassette

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.nessunafiore.meisplayer.R
import kotlin.math.max
import kotlin.math.roundToInt

/** Piezas dibujadas de la grabadora y del casete; se cargan una vez para toda la pantalla. */
class Art(val plate: ImageBitmap, val window: ImageBitmap, val body: ImageBitmap, val hub: ImageBitmap, val reel: ImageBitmap, val paper: ImageBitmap)

val LocalArt = staticCompositionLocalOf<Art> { error("Faltan las imágenes del casete") }

@Composable
fun rememberArt(): Art {
    val plate = ImageBitmap.imageResource(R.drawable.cassette_plate)
    val window = ImageBitmap.imageResource(R.drawable.cassette_window)
    val body = ImageBitmap.imageResource(R.drawable.cassette_body)
    val hub = ImageBitmap.imageResource(R.drawable.cassette_hub)
    val reel = ImageBitmap.imageResource(R.drawable.cassette_reel)
    val paper = ImageBitmap.imageResource(R.drawable.cassette_paper)
    return remember(plate) { Art(plate, window, body, hub, reel, paper) }
}

/** Colores propios del aparato: no cambian con el tema de la app. */
object Deck {
    val ink = Color(0xFF101214)
    val soft = Color(0xFF2B2E31)
    val dark = Color(0xFF17181A)
    val red = Color(0xFF8E1C24)
    val writing = Color(0xFF27356B)
    val paper = Color(0xFFE9D9C6)

    val handwriting = FontFamily.Cursive
    /** Texto grabado en el metal: un brillo fino por debajo. */
    val engraved = TextStyle(color = ink, shadow = Shadow(Color(0x55FFFFFF), Offset(0f, 2f), 0.5f))
}

/** La misma plancha de aluminio en toda la pantalla: cada zona dibuja la parte que le toca y no se ven uniones. */
fun Modifier.metal(plate: ImageBitmap, screen: Size, origin: Offset = Offset.Zero) = drawBehind {
    val scale = max(screen.width / plate.width, screen.height / plate.height)
    drawImage(
        plate, dstOffset = IntOffset(-origin.x.roundToInt(), -origin.y.roundToInt()),
        dstSize = IntSize((plate.width * scale).roundToInt(), (plate.height * scale).roundToInt()),
    )
}
