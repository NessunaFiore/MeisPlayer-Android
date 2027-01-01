package com.nessunafiore.meisplayer.feature.mp3

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nessunafiore.meisplayer.R

/** Colores del cuerpo: luz, medio y sombra del metal; los dos de la rueda y el de sus letras. */
enum class Mp3Color(
    val key: String, @StringRes val label: Int, val light: Color, val body: Color, val shade: Color,
    val wheelLight: Color, val wheelShade: Color, val print: Color, val dark: Boolean = false,
) {
    SILVER("silver", R.string.mp3_silver, Color(0xFFF4F5F6), Color(0xFFCFD2D6), Color(0xFFA2A6AB), Color.White, Color(0xFFE3E5E8), Color(0xFF747980)),
    BLACK("black", R.string.mp3_black, Color(0xFF5A5D62), Color(0xFF34363A), Color(0xFF17181A), Color(0xFF2E3034), Color(0xFF141517), Color(0xFFD9DBDE), true),
    PINK("pink", R.string.mp3_pink, Color(0xFFFF9CCF), Color(0xFFE5559F), Color(0xFF9C2767), Color.White, Color(0xFFECDFE6), Color(0xFF93527A)),
    BLUE("blue", R.string.mp3_blue, Color(0xFF8FC3EE), Color(0xFF4B89C2), Color(0xFF245482), Color.White, Color(0xFFE3E5E8), Color(0xFF747980));

    companion object { fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: SILVER }
}

object Lcd {
    val ink = Color(0xFF111111)
    val soft = Color(0xFF555555)
    val blue = Color(0xFF2172C6)
    val text = TextStyle(color = ink, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
    val small = TextStyle(color = ink, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold)
    val chosen = Brush.verticalGradient(0f to Color(0xFF6DB6F4), 0.49f to Color(0xFF3C8FE0), 0.51f to Color(0xFF2479D0), 1f to Color(0xFF1B66B8))
    val bar = Brush.verticalGradient(0f to Color(0xFFFDFDFE), 0.48f to Color(0xFFDFE2E7), 0.52f to Color(0xFFC6CBD3), 1f to Color(0xFFB3BAC4))
    val night = Brush.verticalGradient(0f to Color(0xFF2B2E33), 0.7f to NIGHT, 1f to NIGHT)
}

private val NIGHT = Color(0xFF050506)

/** Metal del cuerpo: luz inclinada, cantos redondeados y un grano muy fino. */
fun Modifier.aluminium(color: Mp3Color, grain: ImageBitmap): Modifier {
    val tile = ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated))
    return drawBehind {
        drawRect(Brush.linearGradient(0f to color.light, 0.46f to color.body, 1f to color.shade, start = Offset(size.width * 0.35f, 0f), end = Offset(size.width * 0.65f, size.height)))
        drawRect(tile, alpha = 0.38f)
        drawRect(
            Brush.horizontalGradient(
                0f to Color(0x66000000), 0.02f to Color(0x99FFFFFF), 0.07f to Color(0x00FFFFFF), 0.93f to Color(0x00FFFFFF), 0.98f to Color(0x88FFFFFF), 1f to Color(0x66000000),
            ),
        )
    }
}

/** Portada a todo su espacio; sin imagen, una nota sobre gris. */
@Composable
fun Mp3Art(url: String?, modifier: Modifier = Modifier) {
    Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF5D646E), Color(0xFF272B31)))), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.MusicNote, null, Modifier.fillMaxSize(0.4f), tint = Color(0x99FFFFFF))
        if (url != null) AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** Reflejo en el suelo, que se apaga en el color del fondo. */
fun Modifier.reflected(ground: Color = NIGHT, strength: Float = 0.45f) = drawWithContent {
    drawContent()
    val floor = size.height + 1.dp.toPx()
    withTransform({ scale(1f, -1f, Offset(center.x, (size.height + floor) / 2)) }) { this@drawWithContent.drawContent() }
    drawRect(
        Brush.verticalGradient(0f to ground.copy(alpha = 1 - strength), 0.5f to ground, 1f to ground, startY = floor, endY = floor + size.height),
        topLeft = Offset(-1f, floor), size = size.copy(width = size.width + 2f, height = size.height + 1f),
    )
}
