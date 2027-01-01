package com.nessunafiore.meisplayer.feature.mp3

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

private val CLEAR = Color(0x00FFFFFF)

/** Aro de la rueda, hundido en el cuerpo, con sus símbolos y la sombra del dedo. */
fun DrawScope.drawWheel(color: Mp3Color, finger: Offset?, glow: Float) {
    val r = size.minDimension / 2
    // Canto: sombra arriba y luz abajo, como un hueco en el metal.
    drawCircle(Brush.verticalGradient(listOf(Color(0x66000000), Color(0x11000000), Color(0xAAFFFFFF)), 0f, size.height), r + 2.5.dp.toPx(), center)
    drawCircle(Color(0x55000000), r + 1.dp.toPx(), center)
    drawCircle(Brush.linearGradient(listOf(color.wheelLight, color.wheelShade), Offset(size.width * 0.33f, 0f), Offset(size.width * 0.67f, size.height)), r)
    rotate(120f) {
        drawCircle(
            Brush.sweepGradient(
                0f to CLEAR, 0.11f to Color.White.copy(alpha = if (color.dark) 0.2f else 0.35f), 0.25f to CLEAR, 0.53f to Color(0x00000000), 0.64f to Color(0x12000000), 0.72f to CLEAR, 1f to CLEAR,
            ), r,
        )
    }
    // Borde interior y exterior en relieve.
    drawCircle(Brush.verticalGradient(listOf(Color(0x99FFFFFF), CLEAR, Color(0x33000000))), r - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
    val hole = 48.dp.toPx()
    drawCircle(Brush.radialGradient(0f to Color(0x2E000000), hole / (hole * 1.28f) to Color(0x2E000000), 1f to Color(0x00000000), radius = hole * 1.28f), hole * 1.28f)
    if (finger != null && glow > 0) {
        val d = finger.getDistance().coerceAtLeast(0.01f)
        val at = center + Offset(finger.x / d, finger.y / d) * (r * 0.69f)
        drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.2f * glow), Color.Transparent), at, 44.dp.toPx()), 44.dp.toPx(), at)
    }
    val unit = 1.dp.toPx()
    fun triangle(x: Float, y: Float, w: Float) = drawPath(Path().apply { moveTo(x, y); lineTo(x + w * unit, y + 7 * unit); lineTo(x, y + 14 * unit); close() }, color.print)
    fun bar(x: Float, y: Float, w: Float) = drawRect(color.print, Offset(x, y), Size(w * unit, 14 * unit))
    val y = center.y - 7 * unit
    val right = size.width - 52 * unit
    triangle(right, y, 11f); triangle(right + 11 * unit, y, 10f); bar(right + 21 * unit, y, 3f)
    val leftSide = 52 * unit
    triangleBack(leftSide, y, 11f, unit, color.print); triangleBack(leftSide - 11 * unit, y, 10f, unit, color.print); bar(leftSide - 24 * unit, y, 3f)
    val low = size.height - 47 * unit
    val start = center.x - 13.5f * unit
    triangle(start, low, 12f); bar(start + 16 * unit, low, 4f); bar(start + 23 * unit, low, 4f)
}

private fun DrawScope.triangleBack(x: Float, y: Float, w: Float, unit: Float, color: Color) =
    drawPath(Path().apply { moveTo(x, y); lineTo(x - w * unit, y + 7 * unit); lineTo(x, y + 14 * unit); close() }, color)

/** Botón del centro: cóncavo, del color del cuerpo; se oscurece al pulsarlo. */
fun DrawScope.drawCenter(color: Mp3Color, sunk: Float) {
    val r = size.minDimension / 2
    drawCircle(Color(0x77000000), r + 0.8.dp.toPx())
    drawCircle(Brush.verticalGradient(0f to color.shade, 0.55f to color.body, 1f to color.light), r)
    drawCircle(
        Brush.radialGradient(listOf(Color.White.copy(alpha = if (color.dark) 0.25f else 0.55f), CLEAR), Offset(center.x, size.height * 1.15f), r * 1.15f), r,
    )
    drawCircle(Brush.verticalGradient(0f to Color(0x55000000), 0.14f to Color(0x00000000), 1f to Color(0x00000000)), r)
    drawCircle(Color.Black.copy(alpha = 0.18f * sunk), r)
}
