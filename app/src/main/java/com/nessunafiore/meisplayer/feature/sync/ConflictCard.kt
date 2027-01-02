package com.nessunafiore.meisplayer.feature.sync

import android.text.format.DateUtils
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import com.nessunafiore.meisplayer.sync.ConflictKind
import com.nessunafiore.meisplayer.sync.ConflictUi
import com.nessunafiore.meisplayer.sync.OptionUi

/** The same thing was changed on two devices. The latest is already in use; the user may prefer the other. */
@Composable
fun ConflictCard() {
    val vm = syncViewModel()
    val state by vm.state.collectAsState()
    val conflict = state.conflicts.firstOrNull { it.key !in vm.later } ?: return
    val p = Meis.palette
    val context = LocalContext.current
    SurfaceCard(Modifier.padding(horizontal = Space.s4, vertical = Space.s2)) {
        Text(stringResource(R.string.sync_clash), color = p.textMuted)
        Text(subject(conflict), color = p.text)
        conflict.options.forEachIndexed { i, option ->
            val at = DateUtils.formatDateTime(context, option.at, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL)
            val latest = if (i == 0) " · " + stringResource(R.string.sync_latest) else ""
            PillButton(value(conflict, option), { vm.choose(conflict.key, i) }, Modifier.fillMaxWidth(), primary = i == 0)
            Text("${option.device}, $at$latest", color = p.textMuted)
        }
        PillButton(stringResource(R.string.sync_notNow), { vm.postpone(conflict.key) })
    }
}

@Composable
private fun subject(c: ConflictUi): String = when (c.kind) {
    ConflictKind.NAME -> stringResource(R.string.sync_clashName)
    ConflictKind.SONG -> stringResource(R.string.sync_clashSong, c.subject, c.list.ifEmpty { stringResource(R.string.playlists_favorites) })
    ConflictKind.SETTING -> stringResource(R.string.sync_clashSetting, stringResource(setting(c.subject)))
}

private fun setting(key: String) = when (key) {
    "language" -> R.string.settings_language
    "theme" -> R.string.settings_theme
    "lyricsOnline" -> R.string.settings_lyricsOnline
    else -> R.string.sync_color
}

@Composable
private fun value(c: ConflictUi, option: OptionUi): String = when {
    c.kind == ConflictKind.SONG -> stringResource(if (option.value == true) R.string.sync_keep else R.string.sync_remove)
    option.value is Boolean -> stringResource(if (option.value) R.string.sync_on else R.string.sync_off)
    else -> option.value.toString()
}
