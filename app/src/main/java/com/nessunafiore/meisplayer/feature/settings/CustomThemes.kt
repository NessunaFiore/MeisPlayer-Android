package com.nessunafiore.meisplayer.feature.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.settings.Skin

/** Temas que cambian la app entera. Empieza plegado, para que quepan más sin llenar la pantalla. */
@Composable
fun CustomThemes() {
    val vm = graphViewModel { SkinViewModel(skins) }
    val p = Meis.palette
    Row(
        Modifier.fillMaxWidth().clip(Radius.md).border(1.dp, p.border, Radius.md).clickable { vm.open = !vm.open }.padding(horizontal = Space.s4, vertical = Space.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.settings_customThemes), color = p.text, modifier = Modifier.weight(1f))
        Icon(if (vm.open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = p.textMuted)
    }
    AnimatedVisibility(vm.open) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
            Text(stringResource(R.string.settings_skinOffline), color = p.textMuted, style = MaterialTheme.typography.bodyMedium)
            ThemeRow(R.string.theme_cassette, R.drawable.cassette_preview) { vm.wear(Skin.CASSETTE) }
            ThemeRow(R.string.theme_mp3, R.drawable.mp3_preview) { vm.wear(Skin.MP3) }
        }
    }
}

@Composable
private fun ThemeRow(@StringRes name: Int, @DrawableRes picture: Int, onWear: () -> Unit) {
    val p = Meis.palette
    Row(
        Modifier.fillMaxWidth().clip(Radius.md).border(1.dp, p.border, Radius.md).clickable(onClick = onWear).padding(Space.s3),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s4),
    ) {
        Image(painterResource(picture), null, Modifier.size(72.dp))
        Text(stringResource(name), color = p.text, style = MaterialTheme.typography.titleMedium)
    }
}
