package com.nessunafiore.meisplayer.feature.mp3

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val ROW = 27.dp

/** Lista que avanza fila a fila, sin deslizarse, con su barra a la derecha si no cabe entera. */
@Composable
fun Mp3List(rows: List<Row>, stop: Stop, visible: Int, empty: String, modifier: Modifier = Modifier, onTap: (Int) -> Unit) {
    if (rows.isEmpty()) {
        Box(modifier.height(ROW * visible).padding(16.dp), contentAlignment = Alignment.Center) { Text(empty, style = Lcd.text, color = Lcd.soft, textAlign = TextAlign.Center) }
        return
    }
    val at = stop.at.coerceIn(rows.indices)
    val top = scrollTop(stop.top, at, visible, rows.size)
    SideEffect { stop.top = top }
    Row(modifier.height(ROW * visible)) {
        Column(Modifier.weight(1f)) {
            for (i in top until minOf(top + visible, rows.size)) Line(rows[i], i == at) { onTap(i) }
        }
        if (rows.size > visible) ScrollBar(top, visible, rows.size)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Line(row: Row, chosen: Boolean, onTap: () -> Unit) {
    val ink = if (chosen) Color.White else Lcd.ink
    Row(
        Modifier.fillMaxWidth().height(ROW).then(if (chosen) Modifier.background(Lcd.chosen) else Modifier)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onTap).semantics { selected = chosen }.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        row.color?.let { Box(Modifier.size(15.dp).background(it.body, CircleShape).border(1.dp, Color(0x77000000), CircleShape)) }
        // El título largo solo se desplaza en la fila elegida.
        Text(
            row.text, Modifier.weight(1f).then(if (chosen) Modifier.basicMarquee(Int.MAX_VALUE, delayMillis = 900, initialDelayMillis = 900) else Modifier),
            style = Lcd.text, color = ink, maxLines = 1, overflow = if (chosen) TextOverflow.Clip else TextOverflow.Ellipsis,
        )
        val mark = when { row.value.isNotEmpty() -> row.value; row.playing -> "▶"; row.opens != null -> "›"; else -> null }
        if (mark != null) Text(mark, style = Lcd.small, color = if (chosen) Color.White else Lcd.soft, fontSize = if (mark == "›") 17.sp else 12.sp, maxLines = 1)
    }
}

@Composable
private fun ScrollBar(top: Int, visible: Int, count: Int) = Box(
    Modifier.width(9.dp).fillMaxHeight().background(Color(0xFFE6E9ED)).drawBehind {
        drawRect(Color(0xFFB6BCC5), size = Size(1.dp.toPx(), size.height))
        // Con miles de canciones la marca no baja de un tamaño visible.
        val tall = (size.height * visible / count).coerceAtLeast(14.dp.toPx())
        val y = (size.height - tall) * top / (count - visible)
        drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF8FC6F5), Color(0xFF2F80D2))), Offset(2.dp.toPx(), y), Size(size.width - 3.dp.toPx(), tall), CornerRadius(4.dp.toPx()))
    },
)

/** Lo que se puede hacer con la fila al mantener el centro. */
class Choice(val title: String, val options: List<Pair<String, () -> Unit>>) {
    val stop = Stop(Page.Home)
}

@Composable
fun ChoiceBox(choice: Choice, onTap: (Int) -> Unit) = Box(Modifier.fillMaxSize().background(Color(0x77000000)).clickable(remember { MutableInteractionSource() }, null) {}, contentAlignment = Alignment.Center) {
    Column(Modifier.width(232.dp).background(Color.White)) {
        Text(
            choice.title, Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF5D646E), Color(0xFF272B31)))).padding(horizontal = 10.dp, vertical = 6.dp),
            style = Lcd.text, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        choice.options.forEachIndexed { i, (name, _) -> Line(Row(name), i == choice.stop.at) { onTap(i) } }
    }
}
