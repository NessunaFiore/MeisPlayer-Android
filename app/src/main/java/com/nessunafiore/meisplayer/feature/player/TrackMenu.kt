package com.nessunafiore.meisplayer.feature.player

import com.nessunafiore.meisplayer.core.ui.Sheet
import com.nessunafiore.meisplayer.core.ui.SheetActions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.core.ui.SheetAction
import com.nessunafiore.meisplayer.core.ui.pressScale
import com.nessunafiore.meisplayer.data.pins.Pin
import com.nessunafiore.meisplayer.feature.pins.pinAction
import com.nessunafiore.meisplayer.link.LinkTrack
import com.nessunafiore.meisplayer.model.Track

/**
 * Menú contextual de una canción: qué canción es, lo que más se usa en tarjetas y lo demás en lista. Solo sale lo que se puede
 * hacer con ella. playlistId / onRemove activan "quitar de la playlist" / "quitar de la cola".
 */
@Composable
fun TrackMenu(track: Track, onDismiss: () -> Unit, playlistId: Long? = null, onRemove: (() -> Unit)? = null) {
    // Un archivo que solo está en la PC no se puede guardar ni descargar aquí.
    if (track.id.startsWith(LinkTrack.AWAY)) { LaunchedEffect(Unit) { onDismiss() }; return }
    val vm = trackMenuViewModel()
    val toast = LocalToast.current
    val context = LocalContext.current
    val favorites by vm.favorites.collectAsState()
    var picking by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    val isFav = track.id in favorites
    // Una favorita sigue siendo la canción en línea aunque ya se haya bajado: se mira el archivo.
    val onPhone by produceState(vm.seemsDownloaded(track), track.id) { value = vm.isDownloaded(track) }
    val link = if (track.isStream) track.shareLink() else null
    val share = remember(track, link) { shareIntent(context, track, link) }

    val sAdded = stringResource(R.string.toast_queued); val sRadio = stringResource(R.string.toast_radioFailed)
    val sCopied = stringResource(R.string.toast_linkCopied); val sDl = stringResource(R.string.toast_downloadAdded)
    val sRemoved = stringResource(R.string.toast_removed)
    val sNext = stringResource(R.string.toast_playNext); val sShareFailed = stringResource(R.string.toast_shareFailed)
    val sShare = stringResource(R.string.menu_share)

    if (creating) { NewPlaylistWith(track, onDone = onDismiss) { creating = false }; return }

    val main = buildList {
        add(SheetAction(Icons.AutoMirrored.Rounded.PlaylistPlay, stringResource(R.string.menu_playNext)) { onDismiss(); vm.playNext(track); toast(sNext) })
        // La misma hoja pasa a mostrar las playlists.
        add(SheetAction(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.menu_addToPlaylist)) { picking = true })
        if (share != null) add(SheetAction(Icons.Rounded.Share, sShare) {
            onDismiss()
            runCatching { context.startActivity(Intent.createChooser(share, sShare)) }.onFailure { toast(sShareFailed) }
        })
    }
    val pin = pinAction(Pin.of(track))
    val more = buildList {
        add(SheetAction(Icons.Rounded.PlayArrow, stringResource(R.string.menu_playNow)) { vm.play(track) })
        add(SheetAction(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.menu_addToQueue)) { vm.enqueue(track); toast(sAdded) })
        add(SheetAction(Icons.Rounded.Radio, stringResource(R.string.menu_startRadio)) { vm.startRadio(track) { toast(sRadio) } })
        add(SheetAction(if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(if (isFav) R.string.menu_favoriteRemove else R.string.menu_favoriteAdd)) { vm.toggleFavorite(track) })
        pin?.let(::add)
        if (track.isStream && track.downloadable && !onPhone) add(SheetAction(Icons.Rounded.Download, stringResource(R.string.menu_download)) { vm.download(track); toast(sDl) })
        if (link != null) add(SheetAction(Icons.Rounded.Link, stringResource(R.string.menu_copyLink)) {
            (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("link", link)); toast(sCopied)
        })
        if (playlistId != null) add(SheetAction(Icons.Rounded.Delete, stringResource(R.string.menu_removeFromPlaylist), true) { vm.removeFrom(playlistId, track); toast(sRemoved) })
        if (onRemove != null) add(SheetAction(Icons.Rounded.Delete, stringResource(R.string.menu_remove), true) { onRemove() })
    }
    Sheet(onDismiss, tall = true) {
        if (picking) { AddToPlaylist(track, onNew = { creating = true }, onDone = onDismiss); return@Sheet }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            TrackHeader(track)
            // Todas del alto de la que más texto lleve.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                for (action in main) MainAction(action, Modifier.weight(1f))
            }
            Spacer(Modifier.height(Space.s3))
            SheetActions(more, onDismiss)
        }
    }
}

/** Portada, título y artista, en su propio recuadro. */
@Composable
private fun TrackHeader(track: Track) {
    val p = Meis.palette
    Row(
        Modifier.padding(start = Space.s4, end = Space.s4, bottom = Space.s3).fillMaxWidth().clip(Radius.lg).background(p.surface).border(1.dp, p.border, Radius.lg).padding(Space.s3),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3),
    ) {
        Cover(track.coverUrl, 72.dp, shape = Radius.md)
        Column(Modifier.weight(1f)) {
            Text(track.title, style = MaterialTheme.typography.titleLarge, color = p.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Ellipsis(track.artist.ifBlank { track.album }, color = p.textMuted)
        }
    }
}

@Composable
private fun MainAction(action: SheetAction, modifier: Modifier) {
    val p = Meis.palette
    val src = remember { MutableInteractionSource() }
    Column(
        modifier.pressScale(src).fillMaxHeight().heightIn(min = 96.dp).clip(Radius.lg).background(p.surface).border(1.dp, p.border, Radius.lg)
            .clickable(src, null, role = Role.Button, onClick = action.onClick).padding(Space.s2),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s2, Alignment.CenterVertically),
    ) {
        Icon(action.icon, null, tint = p.accent, modifier = Modifier.size(26.dp))
        Text(action.label, style = MaterialTheme.typography.labelMedium, color = p.text, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}
