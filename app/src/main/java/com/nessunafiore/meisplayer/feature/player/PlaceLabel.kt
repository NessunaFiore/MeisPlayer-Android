package com.nessunafiore.meisplayer.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.feature.link.linkViewModel

/** El nombre de la PC donde está la música, o nulo si está aquí. */
@Composable
fun placeName(): String? {
    val away by playerViewModel().away.collectAsState()
    val link by linkViewModel().state.collectAsState()
    return link.pcName?.takeIf { away }
}

@Composable
fun PlaceLabel(name: String, modifier: Modifier = Modifier) {
    val p = Meis.palette
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Space.s1), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Computer, null, tint = p.accent, modifier = Modifier.size(14.dp))
        Text(stringResource(R.string.link_playingOn, name), color = p.accent, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
