package com.nessunafiore.meisplayer.feature.cassette

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.R

@Composable
fun DeckHeader(modifier: Modifier = Modifier, onBack: () -> Unit) {
    Row(modifier.fillMaxWidth().height(50.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack) { Icon(Icons.Rounded.ArrowBack, stringResource(R.string.common_back), tint = Deck.ink) }
        Text(stringResource(R.string.app_name), style = Deck.engraved, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Nombres grabados encima de cada tecla y el botón rojo, que se enciende al sonar. */
@Composable
fun KeyLabels(playing: Boolean, onTapes: () -> Unit) {
    val tapes = stringResource(R.string.cassette_tapes)
    Box(Modifier.size(360.dp, 53.dp)) {
        val names = listOf(
            35 to tapes, 82 to stringResource(R.string.player_previous), 130 to stringResource(R.string.player_next),
            178 to stringResource(R.string.cassette_play), 225 to stringResource(R.string.cassette_stop),
        )
        for ((x, name) in names) Engraved(name, Modifier.offset(x.dp, 22.dp).width(50.dp))
        Box(
            Modifier.offset(284.dp, 2.dp).size(64.dp, 50.dp).clickable(remember { MutableInteractionSource() }, null, onClickLabel = tapes, onClick = onTapes),
        ) {
            Canvas(Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(28.dp)) {
                if (playing) drawCircle(Brush.radialGradient(listOf(Color(0xCCFF4B4B), Color(0x00FF4B4B))))
                drawCircle(if (playing) Color(0xFFFF3B3B) else Color(0xFF7C3035), 7.dp.toPx())
            }
            Engraved(tapes, Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp))
        }
    }
}

@Composable
private fun Engraved(text: String, modifier: Modifier) = Text(
    text, modifier, style = Deck.engraved, fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = (-0.1).sp,
    fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
)

@Composable
fun DeckNotice(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier.padding(horizontal = 30.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xF00C0D0E)).padding(horizontal = 16.dp, vertical = 9.dp),
    color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center,
)
