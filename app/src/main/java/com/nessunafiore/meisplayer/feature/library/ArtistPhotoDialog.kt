package com.nessunafiore.meisplayer.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.nessunafiore.meisplayer.artists.ArtistNames
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.LoadingState
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.core.util.Load

/** Busca artistas y permite elegir la foto; útil cuando hay varios con el mismo nombre. */
@Composable
fun ArtistPhotoDialog(artist: String, onDismiss: () -> Unit) {
    val vm = graphViewModel { ArtistPhotoViewModel(yt, artistPhotos) }
    val p = Meis.palette
    var query by remember { mutableStateOf(ArtistNames.main(artist)) }
    val results by vm.results.collectAsState()
    LaunchedEffect(query) { vm.search(query) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = p.surfaceRaised, titleContentColor = p.text,
        title = { Text(stringResource(R.string.artist_changePhoto)) },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, leadingIcon = { Icon(Icons.Rounded.Search, null) })
                val found = (results as? Load.Done)?.data.orEmpty()
                when {
                    results == Load.Loading -> LoadingState(Modifier.fillMaxWidth().padding(Space.s6))
                    found.isEmpty() -> Text(stringResource(if (results == Load.Failed) R.string.state_errorText else R.string.search_noResults), color = p.textMuted, modifier = Modifier.padding(Space.s4))
                    else -> LazyColumn(Modifier.heightIn(max = 340.dp).padding(top = Space.s2)) {
                        items(found) { r ->
                            Row(
                                Modifier.fillMaxWidth().clip(Radius.md).clickable { r.photo?.let { vm.choose(artist, it) }; onDismiss() }.padding(Space.s2),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Cover(r.photo, 52.dp, shape = Radius.full)
                                Column(Modifier.padding(start = Space.s3)) { Ellipsis(r.name, bold = true); Ellipsis(r.detail, color = p.textMuted) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.common_cancel), color = p.textMuted) } },
    )
}
