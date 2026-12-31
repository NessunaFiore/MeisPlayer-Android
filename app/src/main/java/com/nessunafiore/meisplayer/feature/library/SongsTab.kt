package com.nessunafiore.meisplayer.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.ActionSheet
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.SheetAction
import com.nessunafiore.meisplayer.data.library.SortMode
import com.nessunafiore.meisplayer.data.library.filterQuery
import com.nessunafiore.meisplayer.data.library.sortedBy
import com.nessunafiore.meisplayer.feature.player.TrackList
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel

@Composable
fun sortLabel(m: SortMode) = stringResource(
    when (m) {
        SortMode.TITLE_ASC -> R.string.library_sort_titleAsc; SortMode.TITLE_DESC -> R.string.library_sort_titleDesc
        SortMode.ARTIST -> R.string.library_sort_artist; SortMode.ALBUM -> R.string.library_sort_album
        SortMode.LONGEST -> R.string.library_sort_longest; SortMode.SHORTEST -> R.string.library_sort_shortest
    },
)

/** Canciones con búsqueda local, orden y botones compactos de solo icono (Aleatorio y Reproducir). */
@Composable
fun SongsTab() {
    val player = playerViewModel()
    val library = libraryViewModel()
    val prefs = settingsViewModel()
    val allSongs by library.songs.collectAsState()
    val settings by prefs.state.collectAsState()
    var query by remember { mutableStateOf("") }
    var sorting by remember { mutableStateOf(false) }
    val mode = SortMode.fromKey(settings.sort)
    val songs = remember(allSongs, settings.excludedFolders) { allSongs.filter { it.folder !in settings.excludedFolders } }
    val shown = remember(songs, query, mode) { songs.filterQuery(query).sortedBy(mode) }
    val p = Meis.palette

    if (songs.isEmpty()) { EmptyState(stringResource(R.string.state_emptyTitle), stringResource(R.string.library_empty)); return }
    TrackList(shown, Modifier.fillMaxSize(), header = {
        item {
            Column(Modifier.padding(horizontal = Space.s4)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                    OutlinedTextField(
                        query, { query = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text(stringResource(R.string.library_search)) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    )
                    IconBtn(Icons.Rounded.SwapVert, stringResource(R.string.library_sort), { sorting = true }, tint = p.text)
                }
                Row(
                    Modifier.fillMaxWidth().padding(vertical = Space.s2),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.s2),
                ) {
                    Text(stringResource(R.string.library_count, shown.size), color = p.textMuted, modifier = Modifier.weight(1f))
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(p.surface)
                            .border(1.dp, p.border, CircleShape)
                            .clickable(enabled = shown.isNotEmpty()) { player.playTracks(shown, shuffle = true) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Shuffle, stringResource(R.string.library_shuffle), tint = p.text, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(p.accent)
                            .clickable(enabled = shown.isNotEmpty()) { player.playTracks(shown) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, stringResource(R.string.library_playAll), tint = p.onAccent, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    })
    if (sorting) {
        ActionSheet(stringResource(R.string.library_sort), null, SortMode.entries.map { m ->
            SheetAction(if (m == mode) Icons.Rounded.Check else Icons.Rounded.SwapVert, sortLabel(m)) { prefs.update { it.copy(sort = m.key) } }
        }, { sorting = false })
    }
}
