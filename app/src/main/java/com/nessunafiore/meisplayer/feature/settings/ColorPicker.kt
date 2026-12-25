package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space

private val SUGGESTED = listOf(
    0xF044A8, 0xE5484D, 0xF76B15, 0xFFC53D, 0x46A758, 0x12A594, 0x0091FF, 0x6E56CF, 0xE19094, 0xFFFFFF, 0x8B8D98, 0x16111B, 0x0B1B2B, 0x000000,
)
private val HUES = (0..6).map { Color.hsv((it * 60f).coerceAtMost(360f), 1f, 1f) }

/** Selector visual: cuadro de saturación y brillo, barra de tono y colores sugeridos. [initial] y el resultado son RGB. */
@Composable
fun ColorPickerDialog(title: String, initial: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(0xFF000000.toInt() or initial, it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var saturation by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    val color = Color.hsv(hue, saturation, value)
    val p = Meis.palette
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surfaceRaised, titleContentColor = p.text,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                Box(Modifier.fillMaxWidth().height(44.dp).clip(Radius.md).background(color).border(1.dp, p.border, Radius.md))
                Canvas(Modifier.fillMaxWidth().height(170.dp).clip(Radius.md).touch { x, y -> saturation = x; value = 1f - y }) {
                    drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    thumb(Offset(saturation * size.width, (1f - value) * size.height), color)
                }
                Canvas(Modifier.fillMaxWidth().height(30.dp).clip(Radius.full).touch { x, _ -> hue = x * 360f }) {
                    drawRect(Brush.horizontalGradient(HUES))
                    thumb(Offset(hue / 360f * size.width, size.height / 2), Color.hsv(hue, 1f, 1f))
                }
                FlowChips {
                    for (rgb in SUGGESTED) Box(
                        Modifier.size(32.dp).clip(CircleShape).background(Color(0xFF000000.toInt() or rgb)).border(1.dp, p.textMuted, CircleShape).clickable {
                            val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(0xFF000000.toInt() or rgb, it) }
                            hue = hsv[0]; saturation = hsv[1]; value = hsv[2]
                        },
                    )
                }
            }
        },
        confirmButton = { TextButton({ onPick(color.toArgb() and 0xFFFFFF); onDismiss() }) { Text(stringResource(R.string.common_save), color = p.accent) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.common_cancel), color = p.textMuted) } },
    )
}

/** Toque o arrastre como fracciones 0..1 del tamaño. */
private fun Modifier.touch(onMove: (Float, Float) -> Unit): Modifier = pointerInput(Unit) {
    fun send(o: Offset) = onMove((o.x / size.width).coerceIn(0f, 1f), (o.y / size.height).coerceIn(0f, 1f))
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume(); send(down.position)
        drag(down.id) { it.consume(); send(it.position) }
    }
}

private fun DrawScope.thumb(center: Offset, color: Color) {
    val r = 11.dp.toPx()
    val inside = Offset(center.x.coerceIn(r, size.width - r), center.y.coerceIn(r, size.height - r))
    drawCircle(color, r, inside)
    drawCircle(Color.White, r, inside, style = Stroke(3.dp.toPx()))
    drawCircle(Color.Black.copy(alpha = 0.4f), r + 1.5.dp.toPx(), inside, style = Stroke(1.dp.toPx()))
}
