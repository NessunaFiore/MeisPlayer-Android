package com.nessunafiore.meisplayer.core.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.nessunafiore.meisplayer.core.theme.Meis

/** Texto de una línea que se desliza solo cuando no cabe, como el del reproductor de PC. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Marquee(text: String, modifier: Modifier = Modifier, color: Color = Meis.palette.text, style: TextStyle = LocalTextStyle.current, weight: FontWeight? = null) {
    Text(text, modifier.basicMarquee(Int.MAX_VALUE, delayMillis = 1_500, initialDelayMillis = 1_500), color = color, style = style, fontWeight = weight, maxLines = 1, softWrap = false)
}
