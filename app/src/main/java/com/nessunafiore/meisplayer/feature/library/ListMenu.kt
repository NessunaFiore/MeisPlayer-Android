package com.nessunafiore.meisplayer.feature.library

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.LibraryAddCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.ActionSheet
import com.nessunafiore.meisplayer.core.ui.ConfirmDialog
import com.nessunafiore.meisplayer.core.ui.NameDialog
import com.nessunafiore.meisplayer.core.ui.SheetAction
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.core.util.load
import com.nessunafiore.meisplayer.data.library.Group
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.download.DownloadManager
import com.nessunafiore.meisplayer.feature.pins.pinAction
import com.nessunafiore.meisplayer.feature.pins.pinOf
import com.nessunafiore.meisplayer.feature.player.listLink
import com.nessunafiore.meisplayer.feature.player.listText
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel
import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.streaming.source.MusicCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Una lista que se puede usar sin abrirla. */
sealed interface ListSource {
    val title: String
    suspend fun tracks(library: LibraryRepository, catalog: MusicCatalog): List<Track>

    data class Saved(val id: Long, override val title: String) : ListSource {
        override suspend fun tracks(library: LibraryRepository, catalog: MusicCatalog) = library.tracksOf(id)
    }

    data class Remote(val browseId: String, override val title: String, val cover: String? = null, val detail: String = "") : ListSource {
        override suspend fun tracks(library: LibraryRepository, catalog: MusicCatalog) = catalog.collection(browseId, title).tracks
        /** Un álbum ya se agrupa solo en la biblioteca. */
        val isAlbum get() = browseId.startsWith("MPRE")
        val isArtist get() = browseId.startsWith("UC")
    }

    /** Álbum, artista o carpeta formado con las canciones de la biblioteca. */
    data class Grouped(val kind: GroupKind, val group: Group) : ListSource {
        override val title get() = group.title
        override suspend fun tracks(library: LibraryRepository, catalog: MusicCatalog) = group.tracks
    }

    /** Playlist que lleva la app. */
    data class Auto(val kind: AutoList, override val title: String, val found: List<Track>) : ListSource {
        override suspend fun tracks(library: LibraryRepository, catalog: MusicCatalog) = found
    }
}

/** Reproducir, poner en cola, compartir o descargar listas enteras. Con [known], sus canciones ya leídas, no se vuelven a pedir. */
class ListActions(
    private val library: LibraryRepository, private val catalog: MusicCatalog, private val player: PlayerConnection,
    private val downloads: DownloadManager, private val appScope: CoroutineScope, private val context: Context,
) : ViewModel() {
    private fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    private fun with(source: ListSource, known: List<Track>? = null, use: (List<Track>) -> Unit) {
        if (!known.isNullOrEmpty()) return use(known)
        if (source is ListSource.Remote) say(context.getString(R.string.toast_opening))
        appScope.launch(Dispatchers.Main) {
            val found = load { source.tracks(library, catalog) }
            if (found is Load.Done && found.data.isNotEmpty()) use(found.data) else say(context.getString(R.string.state_errorText))
        }
    }

    fun play(source: ListSource) = play(source, null)
    fun play(source: ListSource, known: List<Track>?) = with(source, known) { player.playTracks(it) }
    fun shuffle(source: ListSource, known: List<Track>? = null) = with(source, known) { player.playTracks(it, shuffle = true) }
    fun enqueue(source: ListSource, known: List<Track>? = null) = with(source, known) { player.enqueue(it); say(context.getString(R.string.toast_queuedCount, it.size)) }
    fun import(source: ListSource.Remote, known: List<Track>? = null) = with(source, known) { tracks ->
        appScope.launch { library.importList(source.title, tracks, source.browseId) }
        say(context.getString(R.string.toast_imported))
    }

    /** El enlace público si lo tiene; si no, sus canciones escritas. [origin]: de dónde se trajo la lista guardada. */
    fun share(from: Context, source: ListSource, origin: String?, known: List<Track>? = null) {
        val link = listLink((source as? ListSource.Remote)?.browseId ?: origin)
        if (link != null) return send(from, source.title, link)
        with(source, known) { tracks -> send(from, source.title, listText(source.title, tracks) { context.getString(R.string.detail_shareMore, it) }) }
    }

    private fun send(from: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TEXT, text)
        runCatching { from.startActivity(Intent.createChooser(intent, context.getString(R.string.menu_share))) }.onFailure { say(context.getString(R.string.toast_shareFailed)) }
    }

    /** Quita de la biblioteca un álbum o playlist; lo descargado se queda. */
    fun forget(listId: Long) { library.deleteList(listId); say(context.getString(R.string.toast_removed)) }

    /** Al bajar una lista de internet, también se guarda como lista en la biblioteca. */
    fun download(source: ListSource, known: List<Track>? = null) = with(source, known) { tracks ->
        val online = tracks.filter { it.isStream && it.downloadable }
        if (online.isEmpty()) return@with say(context.getString(R.string.toast_nothingToDownload))
        downloads.add(online)
        if (source is ListSource.Remote && !source.isAlbum) appScope.launch { library.importList(source.title, tracks, source.browseId) }
        say(context.getString(R.string.toast_downloading, online.size))
    }
}

@Composable
fun listActions(): ListActions {
    val app = LocalContext.current.applicationContext
    return graphViewModel { ListActions(library, catalog, player, downloads, scope, app) }
}

/** Qué se puede hacer con una lista. Lo usan igual su menú y los botones de su página. */
class ListOptions(
    /** Su copia en la biblioteca. */
    val saved: Playlist?,
    /** Si ya está guardada en la biblioteca; null si no es algo que se guarde o se quite. */
    val kept: Boolean?,
    /** Playlist del usuario: se le puede cambiar el nombre y borrarla. */
    val editable: Boolean,
    val downloadable: Boolean,
    val sortable: Boolean,
)

@Composable
fun listOptions(source: ListSource, tracks: List<Track>? = null, inLibrary: Boolean = false): ListOptions {
    val lists by libraryViewModel().playlists.collectAsState()
    return remember(source, tracks, inLibrary, lists) { optionsOf(source, lists, tracks, inLibrary) }
}

/** [inLibrary]: ya sale en la biblioteca, como las de la cuenta, así que no se ofrece guardarla. */
fun optionsOf(source: ListSource, lists: List<Playlist>, tracks: List<Track>? = null, inLibrary: Boolean = false): ListOptions {
    val remote = source as? ListSource.Remote
    val saved = lists.firstOrNull { if (remote != null) it.source == remote.browseId else source is ListSource.Saved && it.id == source.id }
    val known = tracks ?: (source as? ListSource.Grouped)?.group?.tracks ?: (source as? ListSource.Auto)?.found
    return ListOptions(
        saved,
        kept = when {
            remote?.isArtist == true -> null
            remote != null && saved != null || saved?.isAlbum == true -> true
            remote != null && (remote.isAlbum || !inLibrary) -> false
            else -> null
        },
        editable = source is ListSource.Saved && saved != null && !saved.isFavorites && !saved.isAlbum,
        // Sin haberla leído no se sabe: se ofrece y, si no hay nada que bajar, se avisa.
        downloadable = known?.any { it.isStream && it.downloadable } ?: true,
        sortable = source is ListSource.Auto && source.kind != AutoList.OFFLINE,
    )
}

enum class ListDialog { EDIT, DELETE, SORT }

/** Guardar en la biblioteca o quitar. Una playlist puede tener cambios propios: antes de quitarla se pregunta. */
fun toggleKept(source: ListSource, options: ListOptions, tracks: List<Track>?, actions: ListActions, ask: (ListDialog) -> Unit) {
    val saved = options.saved
    when {
        source is ListSource.Remote && saved == null -> actions.import(source, tracks)
        source is ListSource.Remote && saved?.isAlbum == true -> actions.forget(saved.id)
        else -> ask(ListDialog.DELETE)
    }
}

/** Los diálogos de una lista. [onRemoved]: lo que se estaba viendo ya no existe. */
@Composable
fun ListDialogs(dialog: ListDialog?, source: ListSource, saved: Playlist?, onRemoved: () -> Unit, onDismiss: () -> Unit) {
    val library = libraryViewModel()
    val actions = listActions()
    when {
        dialog == ListDialog.SORT -> SortSheet(onDismiss)
        dialog == null || saved == null -> Unit
        dialog == ListDialog.EDIT -> NameDialog(stringResource(R.string.playlists_rename), saved.name, { library.renameList(saved.id, it); onDismiss() }, onDismiss)
        dialog == ListDialog.DELETE -> ConfirmDialog(
            stringResource(if (source is ListSource.Saved && !saved.isAlbum) R.string.playlists_delete else R.string.menu_removeFromLibrary),
            { actions.forget(saved.id); if (source is ListSource.Saved) onRemoved() }, onDismiss,
        )
    }
}

/**
 * Menú de una lista, al mantenerla presionada o desde su página. [tracks]: las que ya se ven. [onSearch]: buscar dentro, solo en
 * su página.
 */
@Composable
fun ListMenu(source: ListSource, inLibrary: Boolean = false, tracks: List<Track>? = null, onSearch: (() -> Unit)? = null, onRemoved: () -> Unit = {}, onDismiss: () -> Unit) {
    val actions = listActions()
    val prefs = settingsViewModel()
    val context = LocalContext.current
    val options = listOptions(source, tracks, inLibrary)
    val grouped = source as? ListSource.Grouped
    val isAlbum = (source as? ListSource.Remote)?.isAlbum == true || options.saved?.isAlbum == true || grouped?.kind == GroupKind.ALBUM
    var open by remember { mutableStateOf(true) }
    var dialog by remember { mutableStateOf<ListDialog?>(null) }
    // La hoja se cierra al elegir; el menú termina cuando tampoco queda ningún diálogo.
    LaunchedEffect(open, dialog) { if (!open && dialog == null) onDismiss() }
    val empty = tracks?.isEmpty() == true
    if (open) ActionSheet(source.title, grouped?.takeIf { it.kind != GroupKind.ARTIST }?.group?.subtitle, buildList {
        if (!empty) {
            add(SheetAction(Icons.Rounded.PlayArrow, stringResource(R.string.player_play)) { actions.play(source, tracks) })
            add(SheetAction(Icons.Rounded.Shuffle, stringResource(R.string.library_shuffleEverything)) { actions.shuffle(source, tracks) })
            add(SheetAction(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.menu_addToQueue)) { actions.enqueue(source, tracks) })
            if (onSearch != null) add(SheetAction(Icons.Rounded.Search, stringResource(if (isAlbum) R.string.detail_searchAlbum else R.string.detail_searchPlaylist), onClick = onSearch))
        }
        pinAction(pinOf(source, options.saved))?.let(::add)
        if (!empty) {
            add(SheetAction(Icons.Rounded.Share, stringResource(R.string.menu_share)) { actions.share(context, source, options.saved?.source, tracks) })
            if (options.downloadable) add(SheetAction(Icons.Rounded.Download, stringResource(R.string.menu_download)) { actions.download(source, tracks) })
        }
        if (options.sortable) add(SheetAction(Icons.Rounded.SwapVert, stringResource(R.string.library_sort)) { dialog = ListDialog.SORT })
        if (options.kept != null && (options.kept || !empty)) add(
            SheetAction(if (options.kept) Icons.Rounded.LibraryAddCheck else Icons.Rounded.LibraryAdd, stringResource(if (options.kept) R.string.menu_removeFromLibrary else R.string.detail_keep)) {
                toggleKept(source, options, tracks, actions) { dialog = it }
            },
        )
        if (options.editable) {
            add(SheetAction(Icons.Rounded.Edit, stringResource(R.string.playlists_edit)) { dialog = ListDialog.EDIT })
            add(SheetAction(Icons.Rounded.Delete, stringResource(R.string.playlists_delete), true) { dialog = ListDialog.DELETE })
        }
        if (grouped?.kind == GroupKind.FOLDER) add(SheetAction(Icons.Rounded.FolderOff, stringResource(R.string.library_excludeFolder)) {
            prefs.update { it.copy(excludedFolders = it.excludedFolders + grouped.group.subtitle) }
            onRemoved()
        })
    }, { open = false })
    ListDialogs(dialog, source, options.saved, onRemoved) { dialog = null }
}
