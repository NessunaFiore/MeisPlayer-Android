package com.nessunafiore.meisplayer.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.account.Profile
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.LocalGraph

/** Canales de la cuenta, con foto; el elegido lleva una marca. */
@Composable
fun ProfileList(profiles: List<Profile>, currentId: String?, onSelect: (Profile) -> Unit) {
    val p = Meis.palette
    Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
        for (profile in profiles) {
            val on = profile.id == currentId
            Row(
                Modifier.fillMaxWidth().clip(Radius.md).background(if (on) p.selected else p.surface).border(1.dp, if (on) p.accent else p.border, Radius.md)
                    .clickable { if (!on) onSelect(profile) }.padding(Space.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(profile.photo, 42.dp, shape = Radius.full)
                Column(Modifier.weight(1f).padding(horizontal = Space.s3)) {
                    Ellipsis(profile.name, color = if (on) p.onSelected else p.text, bold = true)
                    if (profile.byline.isNotBlank()) Ellipsis(profile.byline, color = if (on) p.onSelected.copy(alpha = 0.75f) else p.textMuted)
                }
                if (on) Icon(Icons.Rounded.Check, null, tint = p.accent, modifier = Modifier.padding(end = Space.s2).size(20.dp))
            }
        }
    }
}

/** Tras iniciar sesión con varios canales, pregunta con cuál se escucha música. */
@Composable
fun ProfilePrompt() {
    val g = LocalGraph.current
    val account by g.account.state.collectAsState()
    if (!account.mustChoose) return
    val p = Meis.palette
    AlertDialog(
        // Hay que elegir: cerrar sin más dejaría la cuenta a medias.
        onDismissRequest = {}, containerColor = p.surfaceRaised, titleContentColor = p.text,
        title = { Text(stringResource(R.string.account_chooseProfile)) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                ProfileList(account.profiles, null, g.account::select)
            }
        },
        confirmButton = {},
    )
}
