package com.nessunafiore.meisplayer.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.spotify.SpotifyAuth

private const val PANEL = "https://developer.spotify.com/dashboard"

/** Cómo crear la app en Spotify y copiar su Client ID. Empieza plegado: ocupa casi toda la pantalla. */
@Composable
fun SpotifyGuide() {
    val p = Meis.palette
    val context = LocalContext.current
    val toast = LocalToast.current
    val copied = stringResource(R.string.spotify_copied)
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(Radius.md).border(1.dp, p.border, Radius.md).clickable { open = !open }.padding(horizontal = Space.s4, vertical = Space.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.spotify_how), color = p.text, modifier = Modifier.weight(1f))
        Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = p.textMuted)
    }
    AnimatedVisibility(open) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            Step(1, R.string.spotify_step1, R.drawable.spotify_step1) {
                PillButton(stringResource(R.string.spotify_openPanel), { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PANEL))) } }, icon = Icons.Rounded.OpenInNew)
            }
            Step(2, R.string.spotify_step2, R.drawable.spotify_step2) {
                PillButton(SpotifyAuth.REDIRECT, {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("redirect", SpotifyAuth.REDIRECT))
                    toast(copied)
                }, icon = Icons.Rounded.ContentCopy)
            }
            Step(3, R.string.spotify_step3, R.drawable.spotify_step3)
            Step(4, R.string.spotify_step4, R.drawable.spotify_step4)
            Step(5, R.string.spotify_step5)
        }
    }
}

@Composable
private fun Step(number: Int, text: Int, image: Int? = null, action: @Composable () -> Unit = {}) = Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
    val p = Meis.palette
    Box(Modifier.size(24.dp).clip(CircleShape).background(p.accent), contentAlignment = Alignment.Center) { Text("$number", color = p.bg) }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s2)) {
        Text(stringResource(text), color = p.text)
        action()
        if (image != null) Image(painterResource(image), null, Modifier.fillMaxWidth().clip(Radius.md), contentScale = ContentScale.FillWidth)
    }
}
