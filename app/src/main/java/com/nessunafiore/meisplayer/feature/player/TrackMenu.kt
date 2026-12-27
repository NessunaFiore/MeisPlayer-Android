package com.nessunafiore.meisplayer.feature.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.ActionSheet
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.core.ui.PlaylistPicker
import com.nessunafiore.meisplayer.core.ui.SheetAction
import com.nessunafiore.meisplayer.model.Track
import kotlinx.coroutines.launch

/** Menú contextual de una canción. playlistId / onRemove activan "quitar de la lista" / "quitar de la cola". */
@Composable
fun TrackMenu(track: Track, onDismiss: () -> Unit, playlistId: Long? = null, onRemove: (() -> Unit)? = null) {
    val g = LocalGraph.current
    val toast = LocalToast.current
    val context = LocalContext.current
    val favorites by g.library.favorites.collectAsState()
    val lists by g.library.playlists.collectAsState()
    var picking by remember { mutableStateOf(false) }
    val isFav = track.id in favorites
    // Una favorita sigue siendo la canción en línea aunque ya se haya bajado: se mira el archivo.
    val onPhone by produceState(track.videoId?.let(g.downloads::known) == true, track.id) { value = g.downloads.has(track) }

    val sAdded = stringResource(R.string.toast_queued); val sRadio = stringResource(R.string.toast_radioFailed)
    val sCopied = stringResource(R.string.toast_linkCopied); val sDl = stringResource(R.string.toast_downloadAdded)
    val sAddedList = stringResource(R.string.toast_added); val sRemoved = stringResource(R.string.toast_removed)

    if (picking) {
        PlaylistPicker(
            lists, onPick = { g.library.addToList(it.id, listOf(track)); toast(sAddedList) },
            onCreate = { name -> g.scope.launch { g.library.importList(name, listOf(track)) } },
            onDismiss = { picking = false; onDismiss() },
        )
        return
    }

    val actions = buildList {
        add(SheetAction(Icons.Rounded.PlayArrow, stringResource(R.string.menu_playNow)) { g.player.playNow(track) })
        add(SheetAction(Icons.Rounded.QueueMusic, stringResource(R.string.menu_addToQueue)) { g.player.enqueue(listOf(track)); toast(sAdded) })
        add(SheetAction(Icons.Rounded.Radio, stringResource(R.string.menu_startRadio)) { PlayerActions.startRadio(g, track) { toast(sRadio) } })
        add(SheetAction(if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(if (isFav) R.string.menu_favoriteRemove else R.string.menu_favoriteAdd)) { g.library.toggleFavorite(track) })
        add(SheetAction(Icons.Rounded.PlaylistAdd, stringResource(R.string.menu_addToPlaylist)) { picking = true })
        if (track.isStream) {
            if (track.downloadable && !onPhone) add(SheetAction(Icons.Rounded.Download, stringResource(R.string.menu_download)) { g.downloads.add(listOf(track)); toast(sDl) })
            PlayerActions.shareLink(track)?.let { link ->
                add(SheetAction(Icons.Rounded.Link, stringResource(R.string.menu_share)) {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("link", link)); toast(sCopied)
                })
            }
        }
        if (playlistId != null) add(SheetAction(Icons.Rounded.Delete, stringResource(R.string.menu_removeFromPlaylist), true) { g.library.removeFromList(playlistId, track.id); toast(sRemoved) })
        if (onRemove != null) add(SheetAction(Icons.Rounded.Delete, stringResource(R.string.menu_remove), true) { onRemove() })
    }
    ActionSheet(track.title, track.artist, actions, onDismiss)
}
