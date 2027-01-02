package com.nessunafiore.meisplayer.feature.player

import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.ListRow
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.core.ui.NameDialog
import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.launch

/** Dónde se puede añadir una canción a mano: Favoritos y las playlists del usuario. Ni los álbumes ni Local y YouTube, que se llenan solas. */
fun destinations(lists: List<Playlist>): List<Playlist> = lists.filterNot { it.isAlbum }.sortedByDescending { it.isFavorites }

/** Contenido de la hoja «Añadir a playlist». [onNew]: pedir el nombre de una nueva. [onDone]: ya se añadió. */
@Composable
fun ColumnScope.AddToPlaylist(track: Track, onNew: () -> Unit, onDone: () -> Unit) {
    val p = Meis.palette
    val vm = trackMenuViewModel()
    val toast = LocalToast.current
    val text = LocalContext.current.resources
    val scope = rememberCoroutineScope()
    val saved by vm.playlists.collectAsState()
    val lists = remember(saved) { destinations(saved) }
    // Null hasta saberlo: mientras, no se puede elegir.
    val inside by produceState<Set<Long>?>(null, track.id, saved) { value = vm.listsWith(track) }
    var adding by remember { mutableStateOf<Long?>(null) }
    var failed by remember { mutableStateOf(false) }

    Text(
        stringResource(R.string.menu_addToPlaylist), Modifier.semantics { heading() }.padding(horizontal = Space.s5, vertical = Space.s2),
        color = p.text, style = MaterialTheme.typography.titleLarge,
    )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Space.s4).height(64.dp).clip(Radius.md).clickable(enabled = adding == null, role = Role.Button, onClick = onNew).padding(horizontal = Space.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).clip(Radius.md).background(p.accent), Alignment.Center) { Icon(Icons.Rounded.Add, null, tint = p.onAccent, modifier = Modifier.size(26.dp)) }
        Ellipsis(stringResource(R.string.playlists_new), Modifier.padding(horizontal = Space.s3), bold = true)
    }
    if (failed) Text(stringResource(R.string.playlists_addFailed), Modifier.padding(horizontal = Space.s5, vertical = Space.s2), color = p.danger)
    LazyColumn(Modifier.weight(1f, fill = false), contentPadding = PaddingValues(start = Space.s4, end = Space.s4, bottom = Space.s5)) {
        items(lists, key = { it.id }) { list ->
            val name = if (list.isFavorites) stringResource(R.string.playlists_favorites) else list.name
            val has = inside?.contains(list.id) == true
            ListRow(
                name, if (has) stringResource(R.string.playlists_has) else stringResource(R.string.library_tracks, list.count.toString()), list.cover,
                onClick = {
                    adding = list.id; failed = false
                    scope.launch {
                        val done = vm.addTo(list.id, track)
                        adding = null; failed = !done
                        if (done) { toast(text.getString(R.string.toast_addedTo, name)); onDone() }
                    }
                },
                icon = if (list.isFavorites) Icons.Rounded.Favorite else Icons.Rounded.MusicNote, enabled = inside != null && !has && adding == null,
                trailing = when {
                    adding == list.id -> ({ CircularProgressIndicator(Modifier.size(20.dp), color = p.accent, strokeWidth = 2.dp) })
                    has -> ({ Icon(Icons.Rounded.Check, null, tint = p.accent, modifier = Modifier.padding(end = Space.s2).size(22.dp)) })
                    else -> null
                },
            )
        }
        if (lists.none { !it.isFavorites }) item { Text(stringResource(R.string.playlists_firstHint), Modifier.padding(Space.s2), color = p.textMuted) }
    }
}

/** Crea una playlist con la canción dentro. Si falla, el nombre escrito sigue ahí para volver a probar. */
@Composable
fun NewPlaylistWith(track: Track, onDone: () -> Unit, onDismiss: () -> Unit) {
    val vm = trackMenuViewModel()
    val toast = LocalToast.current
    val text = LocalContext.current.resources
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    NameDialog(
        stringResource(R.string.playlists_new), busy = busy, error = if (failed) stringResource(R.string.playlists_addFailed) else null,
        onConfirm = { name ->
            busy = true; failed = false
            scope.launch {
                val done = vm.addToNew(name, track)
                busy = false; failed = !done
                if (done) { toast(text.getString(R.string.toast_createdWith, name)); onDone() }
            }
        },
        onDismiss = { if (!busy) onDismiss() },
    )
}
