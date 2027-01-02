package com.nessunafiore.meisplayer.core.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space

/** Latido suave de las siluetas. Uno por bloque; solo cambia la transparencia, así que nada se vuelve a medir. TalkBack lee «Cargando». */
fun Modifier.skeleton(): Modifier = composed {
    val alpha = rememberInfiniteTransition(label = "skeleton").animateFloat(0.45f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a")
    val label = stringResource(R.string.state_loading)
    clearAndSetSemantics { contentDescription = label }.graphicsLayer { this.alpha = alpha.value }
}

/** Hueco de una portada, una foto o cualquier bloque. */
@Composable
fun Bone(modifier: Modifier, shape: Shape = Radius.sm) = Box(modifier.clip(shape).background(Meis.palette.surfaceRaised))

/** Hueco de un texto: ocupa el alto de su renglón, aunque se vea más fino. */
@Composable
fun TextBone(width: Dp, style: TextStyle, modifier: Modifier = Modifier) {
    val line = with(LocalDensity.current) { style.lineHeight.toDp() }
    Box(modifier.height(line), contentAlignment = Alignment.CenterStart) { Bone(Modifier.size(width, line * 0.6f)) }
}

/** Silueta de [TrackRow]. */
@Composable
fun TrackRowSkeleton(index: Int = 0) {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = Space.s4), verticalAlignment = Alignment.CenterVertically) {
        Bone(Modifier.size(52.dp), Radius.md)
        Column(Modifier.weight(1f).padding(horizontal = Space.s3), verticalArrangement = Arrangement.spacedBy(Space.s2)) {
            Bone(Modifier.fillMaxWidth(listOf(0.8f, 0.6f, 0.7f)[index % 3]).height(12.dp))
            Bone(Modifier.fillMaxWidth(listOf(0.45f, 0.5f, 0.35f)[index % 3]).height(10.dp))
        }
        Bone(Modifier.size(28.dp, 10.dp))
    }
}
