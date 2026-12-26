package com.nessunafiore.meisplayer.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Radius

/** Siempre oscuro sobre blanco: con los colores del tema algunas cámaras no lo leen. */
private val Ink = Color(0xFF571445)
private val Eye = Color(0xFF971A5A)
private const val HOLE = 7
private const val EYE = 7

/** QR con el icono de MeisPlayer en el centro. */
@Composable
fun QrImage(text: String, description: String, size: Dp) {
    val matrix = remember(text) { Encoder.encode(text, ErrorCorrectionLevel.H).matrix }
    val n = matrix.width
    // Cuatro módulos de margen, como pide la norma.
    val module = size / (n + 8)
    Box(Modifier.size(size).clip(Radius.lg).background(Color.White).semantics { contentDescription = description }.padding(module * 4), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = this.size.width / n
            val from = (n - HOLE) / 2
            for (y in 0 until n) for (x in 0 until n) {
                val hole = x in from until from + HOLE && y in from until from + HOLE
                val eye = (y < EYE && (x < EYE || x >= n - EYE)) || (x < EYE && y >= n - EYE)
                // Un pelo más grande para que no se vean líneas entre módulos.
                if (!hole && !eye && matrix.get(x, y).toInt() == 1) drawRect(Ink, Offset(x * c, y * c), Size(c + 0.6f, c + 0.6f))
            }
            eye(0f, 0f, c); eye((n - EYE) * c, 0f, c); eye(0f, (n - EYE) * c, c)
        }
        Image(painterResource(R.drawable.ic_mei_app), null, Modifier.size(module * (HOLE - 0.8f)))
    }
}

private fun DrawScope.eye(x: Float, y: Float, c: Float) {
    drawRoundRect(Ink, Offset(x, y), Size(7 * c, 7 * c), CornerRadius(1.6f * c))
    drawRoundRect(Color.White, Offset(x + c, y + c), Size(5 * c, 5 * c), CornerRadius(1.2f * c))
    drawRoundRect(Eye, Offset(x + 2 * c, y + 2 * c), Size(3 * c, 3 * c), CornerRadius(0.7f * c))
}
