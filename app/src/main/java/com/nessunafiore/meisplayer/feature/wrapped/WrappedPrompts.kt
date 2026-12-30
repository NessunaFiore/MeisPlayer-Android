package com.nessunafiore.meisplayer.feature.wrapped

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.wrapped.WrappedNotice
import com.nessunafiore.meisplayer.wrapped.WrappedPeriod
import com.nessunafiore.meisplayer.wrapped.WrappedSummary

internal fun seasonLava(quarter: Int): List<Color> = when (quarter) {
    1 -> listOf(Color(0xFF0EA5E9), Color(0xFF6366F1), Color(0xFF14B8A6))
    2 -> listOf(Color(0xFFF97316), Color(0xFFF43F5E), Color(0xFFEAB308))
    3 -> listOf(Color(0xFFA855F7), Color(0xFFEC4899), Color(0xFFF97316))
    else -> listOf(Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFFF43F5E))
}

/** Banner limpio en Explorar (solo aparece tras guardar la lista del Wrapped). */
@Composable
fun WrappedBanner(summary: WrappedSummary, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val label = WrappedNotice.periodLabel(context, summary.period)
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s2)
            .clip(shape).border(1.dp, Color(0x66F472B6), shape),
    ) {
        LavaCanvas(seasonLava(summary.quarter), Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Cover(summary.topArtists.firstOrNull()?.sample?.coverUrl, 54.dp, shape = RoundedCornerShape(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("WRAPPED ${label.uppercase()}", fontSize = 10.sp, fontWeight = FontWeight.Black, color = Color(0xFFFBCFE8))
                    Text(
                        stringResource(if (summary.isAnnual) R.string.wrapped_bannerTitle else R.string.wrapped_seasonTitle),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp).clip(CircleShape).background(Color(0x55000000))) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.common_close), tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
            Button(
                onClick = onOpen,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF110C14)),
                modifier = Modifier.height(36.dp),
            ) { Text(stringResource(R.string.wrapped_seeMyYear, label), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Ventana emergente única al estar listo el Wrapped del periodo. */
@Composable
fun WrappedPopup(period: WrappedPeriod, onOpen: () -> Unit, onLater: () -> Unit) {
    val context = LocalContext.current
    val label = WrappedNotice.periodLabel(context, period)
    Dialog(onDismissRequest = onLater) {
        val shape = RoundedCornerShape(28.dp)
        Box(Modifier.fillMaxWidth().clip(shape).border(1.dp, Color(0x66F472B6), shape)) {
            LavaCanvas(seasonLava(period.quarter), Modifier.matchParentSize())
            Column(
                Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("WRAPPED ${label.uppercase()}", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color(0xFFFBCFE8))
                Text(stringResource(R.string.wrapped_popupTitle, label), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center)
                Text(
                    stringResource(if (period.isAnnual) R.string.wrapped_introSub else R.string.wrapped_seasonSub, label),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEC4899), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                ) { Text(stringResource(R.string.wrapped_seeMyYear, label), fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = onLater,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.wrapped_later)) }
            }
        }
    }
}
