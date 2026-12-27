package com.nessunafiore.meisplayer.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import androidx.compose.material3.MaterialTheme

@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.headlineLarge, color = Meis.palette.text, modifier = modifier.padding(horizontal = Space.s5, vertical = Space.s2))
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = Meis.palette.text, modifier = modifier.padding(horizontal = Space.s4, vertical = Space.s2))
}

/** Botón en forma de píldora: relleno con el acento (principal) o con borde (secundario). */
@Composable
fun PillButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, primary: Boolean = false, enabled: Boolean = true,
    leading: @Composable (() -> Unit)? = null,
) {
    val p = Meis.palette
    val bg = if (primary) p.accent else p.surface
    val fg = if (primary) p.onAccent else p.text
    val src = remember { MutableInteractionSource() }
    Row(
        modifier.pressScale(src).clip(Radius.full).background(bg).then(if (primary) Modifier else Modifier.border(BorderStroke(1.dp, p.border), Radius.full))
            .clickable(src, null, enabled = enabled, onClick = onClick).padding(horizontal = Space.s5, vertical = Space.s3),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        leading?.invoke()
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Text(text, color = if (enabled) fg else p.textMuted, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Pestaña/filtro en píldora; la seleccionada usa --color-selected como en la biblioteca del escritorio. */
@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, leading: @Composable (() -> Unit)? = null) {
    val p = Meis.palette
    val src = remember { MutableInteractionSource() }
    Row(
        modifier.pressScale(src).clip(Radius.full).background(if (selected) p.selected else p.surface)
            .then(if (selected) Modifier.border(1.dp, p.accent, Radius.full) else Modifier.border(1.dp, p.border, Radius.full))
            .clickable(src, null, onClick = onClick).padding(horizontal = Space.s4, vertical = Space.s2 + 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        leading?.invoke()
        Text(text, color = if (selected) p.onSelected else p.textMuted, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun SurfaceCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val p = Meis.palette
    Box(modifier.fillMaxWidth().clip(Radius.lg).background(p.surface).border(1.dp, p.border, Radius.lg).padding(Space.s4)) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) { content() }
    }
}

@Composable
fun EmptyState(title: String, text: String? = null, modifier: Modifier = Modifier.fillMaxSize()) {
    Column(modifier.padding(Space.s6), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Meis.palette.text, textAlign = TextAlign.Center)
        if (text != null) Text(text, color = Meis.palette.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Space.s2))
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Meis.palette.accent, strokeWidth = 3.dp) }
}

@Composable
fun ErrorState(onRetry: (() -> Unit)?, modifier: Modifier = Modifier.fillMaxSize()) {
    Column(modifier.padding(Space.s6), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.ErrorOutline, null, tint = Meis.palette.danger, modifier = Modifier.size(36.dp))
        Text(stringResource(R.string.state_errorTitle), style = MaterialTheme.typography.titleLarge, color = Meis.palette.text, modifier = Modifier.padding(top = Space.s2))
        Text(stringResource(R.string.state_errorText), color = Meis.palette.textMuted, textAlign = TextAlign.Center)
        if (onRetry != null) PillButton(stringResource(R.string.state_retry), onRetry, Modifier.padding(top = Space.s4), primary = true)
    }
}

@Composable
fun Ellipsis(text: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = Meis.palette.text, bold: Boolean = false) {
    Text(text, modifier, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
}

val ScreenPadding = PaddingValues(horizontal = Space.s4)
