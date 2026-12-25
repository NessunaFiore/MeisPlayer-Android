package com.nessunafiore.meisplayer.core.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Sizes
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** Botón de icono vectorial; description es obligatoria para accesibilidad. */
@Composable
fun IconBtn(
    icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    tint: Color = Meis.palette.text, size: Dp = Sizes.control, iconSize: Dp = 22.dp, enabled: Boolean = true,
) {
    val src = remember { MutableInteractionSource() }
    Box(
        modifier.pressScale(src, 0.86f).size(size).clip(Radius.full).semantics { contentDescription = description }
            .clickable(src, null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (enabled) tint else tint.copy(alpha = 0.4f), modifier = Modifier.size(iconSize)) }
}

/** Botón redondo con el acento: play/pausa. */
@Composable
fun PlayButton(icon: ImageVector, description: String, onClick: () -> Unit, size: Dp = Sizes.controlLg + 8.dp) {
    val p = Meis.palette
    val src = remember { MutableInteractionSource() }
    Box(
        Modifier.pressScale(src, 0.9f).size(size).shadow(14.dp, Radius.full, ambientColor = p.accent, spotColor = p.accent)
            .clip(Radius.full).background(p.accent).semantics { contentDescription = description }
            .clickable(src, null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(icon, transitionSpec = { (scaleIn(tween(180)) + fadeIn(tween(180))) togetherWith (scaleOut(tween(120)) + fadeOut(tween(120))) }, label = "playicon") { ic ->
            Icon(ic, null, tint = p.onAccent, modifier = Modifier.size(size * 0.5f))
        }
    }
}
