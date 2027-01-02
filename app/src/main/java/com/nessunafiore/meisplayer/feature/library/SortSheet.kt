package com.nessunafiore.meisplayer.feature.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.ActionSheet
import com.nessunafiore.meisplayer.core.ui.SheetAction
import com.nessunafiore.meisplayer.data.library.SortMode
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel

@Composable
fun sortLabel(m: SortMode) = stringResource(
    when (m) {
        SortMode.TITLE_ASC -> R.string.library_sort_titleAsc; SortMode.TITLE_DESC -> R.string.library_sort_titleDesc
        SortMode.ARTIST -> R.string.library_sort_artist; SortMode.ALBUM -> R.string.library_sort_album
        SortMode.LONGEST -> R.string.library_sort_longest; SortMode.SHORTEST -> R.string.library_sort_shortest
    },
)

/** Elige el orden de las canciones; se recuerda. */
@Composable
fun SortSheet(onDismiss: () -> Unit) {
    val prefs = settingsViewModel()
    val settings by prefs.state.collectAsState()
    val mode = SortMode.fromKey(settings.sort)
    ActionSheet(stringResource(R.string.library_sort), null, SortMode.entries.map { m ->
        SheetAction(if (m == mode) Icons.Rounded.Check else Icons.Rounded.SwapVert, sortLabel(m)) { prefs.update { it.copy(sort = m.key) } }
    }, onDismiss)
}
