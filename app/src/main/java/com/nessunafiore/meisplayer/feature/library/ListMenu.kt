package com.nessunafiore.meisplayer.feature.library

import com.nessunafiore.meisplayer.feature.pins.pinOf
import com.nessunafiore.meisplayer.feature.pins.pinAction
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel
import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.data.library.Group
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import android.content.Context
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.download.DownloadManager
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.streaming.source.MusicCatalog
import kotlinx.coroutines.CoroutineScope
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.ActionSheet
import com.nessunafiore.meisplayer.core.ui.SheetAction
import com.nessunafiore.meisplayer.core.util.Load
import com.nessunafiore.meisplayer.core.util.load
import com.nessunafiore.meisplayer.model.Track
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
}

/** Reproducir, poner en cola o descargar listas enteras. */
class ListActions(
    private val library: LibraryRepository, private val catalog: MusicCatalog, private val player: PlayerConnection,
    private val downloads: DownloadManager, private val appScope: CoroutineScope, private val context: Context,
) : ViewModel() {
    private fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    private fun with(source: ListSource, use: (List<Track>) -> Unit) {
        if (source is ListSource.Remote) say(context.getString(R.string.toast_opening))
        appScope.launch(Dispatchers.Main) {
            val found = load { source.tracks(library, catalog) }
            if (found is Load.Done && found.data.isNotEmpty()) use(found.data) else say(context.getString(R.string.state_errorText))
        }
    }

    fun play(source: ListSource) = with(source) { player.playTracks(it) }
    fun enqueue(source: ListSource) = with(source, ::enqueue)
    fun download(source: ListSource) = with(source) { download(it, source as? ListSource.Remote) }
    fun import(source: ListSource.Remote) = with(source) { import(it, source) }

    /** Se guarda en la biblioteca sin descargarla. */
    fun import(tracks: List<Track>, list: ListSource.Remote) {
        appScope.launch { library.importList(list.title, tracks, list.browseId) }
        say(context.getString(R.string.toast_imported))
    }

    /** Quita de la biblioteca un álbum guardado; lo descargado se queda. */
    fun forget(listId: Long) { library.deleteList(listId); say(context.getString(R.string.toast_removed)) }

    fun enqueue(tracks: List<Track>) { player.enqueue(tracks); say(context.getString(R.string.toast_queuedCount, tracks.size)) }

    /** Al bajar una lista de internet, también se guarda como lista en la biblioteca. */
    fun download(tracks: List<Track>, list: ListSource.Remote? = null) {
        val online = tracks.filter { it.isStream && it.downloadable }
        if (online.isEmpty()) return say(context.getString(R.string.toast_nothingToDownload))
        downloads.add(online)
        if (list != null && !list.isAlbum) appScope.launch { library.importList(list.title, tracks, list.browseId) }
        say(context.getString(R.string.toast_downloading, online.size))
    }
}

@Composable
fun listActions(): ListActions {
    val app = LocalContext.current.applicationContext
    return graphViewModel { ListActions(library, catalog, player, downloads, scope, app) }
}

/** Copia guardada en la biblioteca de un álbum o playlist de YouTube Music, o null. */
@Composable
fun savedCopy(source: ListSource): Playlist? {
    val lists by libraryViewModel().playlists.collectAsState()
    return lists.firstOrNull { if (source is ListSource.Remote) it.source == source.browseId else source is ListSource.Saved && it.id == source.id }
}

/** Al mantener presionada una lista. [inLibrary]: ya sale en la biblioteca, así que no se ofrece importarla. */
@Composable
fun ListMenu(source: ListSource, inLibrary: Boolean = false, onDismiss: () -> Unit) {
    val actions = listActions()
    val prefs = settingsViewModel()
    val saved = savedCopy(source)
    val remote = source as? ListSource.Remote
    val grouped = source as? ListSource.Grouped
    ActionSheet(source.title, grouped?.takeIf { it.kind != GroupKind.ARTIST }?.group?.subtitle, buildList {
        add(SheetAction(Icons.Rounded.PlayArrow, stringResource(R.string.menu_playNow)) { actions.play(source) })
        add(SheetAction(Icons.Rounded.QueueMusic, stringResource(R.string.menu_addToQueue)) { actions.enqueue(source) })
        if (grouped == null || grouped.group.tracks.any { it.isStream }) add(SheetAction(Icons.Rounded.Download, stringResource(R.string.menu_download)) { actions.download(source) })
        if (saved?.isAlbum == true) add(SheetAction(Icons.Rounded.Favorite, stringResource(R.string.menu_removeFromLibrary), true) { actions.forget(saved.id) })
        else if (remote?.isAlbum == true) add(SheetAction(Icons.Rounded.FavoriteBorder, stringResource(R.string.menu_favoriteAdd)) { actions.import(remote) })
        else if (remote != null && !remote.isArtist && !inLibrary) add(SheetAction(Icons.Rounded.PlaylistAdd, stringResource(R.string.playlists_import)) { actions.import(remote) })
        pinAction(pinOf(source, saved))?.let(::add)
        if (grouped?.kind == GroupKind.FOLDER) add(SheetAction(Icons.Rounded.FolderOff, stringResource(R.string.library_excludeFolder)) {
            prefs.update { it.copy(excludedFolders = it.excludedFolders + grouped.group.subtitle) }
        })
    }, onDismiss)
}
