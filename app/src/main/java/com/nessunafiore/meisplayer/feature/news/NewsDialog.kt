package com.nessunafiore.meisplayer.feature.news

import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.offset
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.news.NEWS

/** Lo nuevo de esta versión; sale una sola vez al abrir la app después de actualizarla. */
@Composable
fun NewsDialog(onThemes: () -> Unit, onClose: () -> Unit) = Dialog(onClose) {
    val p = Meis.palette
    Column(
        Modifier.fillMaxWidth().clip(Radius.lg).background(p.surface).border(1.dp, p.border, Radius.lg).padding(Space.s5),
        verticalArrangement = Arrangement.spacedBy(Space.s4),
    ) {
        Text(stringResource(R.string.news_title, NEWS), style = MaterialTheme.typography.titleLarge, color = p.text)
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            Item(R.string.news_skins, R.string.news_skinsText) {
                Image(painterResource(R.drawable.cassette_preview), null, Modifier.size(46.dp).offset((-5).dp, 8.dp).rotate(-8f))
                Image(painterResource(R.drawable.mp3_preview), null, Modifier.size(44.dp).offset(13.dp, (-5).dp).rotate(8f))
            }
            Item(R.string.news_devices, R.string.news_devicesText) { Symbol(Icons.Rounded.Devices) }
            Item(R.string.news_downloads, R.string.news_downloadsText) { Symbol(Icons.Rounded.Download) }
        }
        Column {
            Button(onThemes, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(p.accent, p.onAccent)) { Text(stringResource(R.string.news_themes)) }
            TextButton(onClose, Modifier.fillMaxWidth()) { Text(stringResource(R.string.news_close), color = p.textMuted) }
        }
    }
}

@Composable
private fun Item(@StringRes title: Int, @StringRes text: Int, picture: @Composable () -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s4)) {
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) { picture() }
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = Meis.palette.text)
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = Meis.palette.textMuted)
        }
    }

@Composable
private fun Symbol(icon: ImageVector) = Icon(icon, null, Modifier.size(32.dp), tint = Meis.palette.accent)
