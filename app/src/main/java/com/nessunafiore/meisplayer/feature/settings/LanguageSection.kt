package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.core.i18n.Language
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.ui.SurfaceCard

/** Cada idioma con su propio nombre; el elegido lleva la marca. */
@Composable
fun LanguageSection(onChanged: () -> Unit) {
    val prefs = settingsViewModel()
    val s by prefs.state.collectAsState()
    val p = Meis.palette
    SurfaceCard {
        for (l in Language.entries) {
            val chosen = (s.language ?: Language.ES) == l
            Row(
                Modifier.fillMaxWidth().clip(Radius.md).selectable(chosen, role = Role.RadioButton) { if (!chosen) { prefs.update { it.copy(language = l) }; onChanged() } }.heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(l.nativeName, color = if (chosen) p.accent else p.text, modifier = Modifier.weight(1f))
                if (chosen) Icon(Icons.Rounded.Check, null, tint = p.accent, modifier = Modifier.size(22.dp))
            }
        }
    }
}
