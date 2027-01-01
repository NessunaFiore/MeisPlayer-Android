package com.nessunafiore.meisplayer.feature.skins

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.library.Group
import com.nessunafiore.meisplayer.data.library.LibraryRepository
import com.nessunafiore.meisplayer.data.library.groupByAlbum
import com.nessunafiore.meisplayer.data.library.groupByArtist
import com.nessunafiore.meisplayer.data.settings.SettingsStore
import com.nessunafiore.meisplayer.data.settings.Skin
import com.nessunafiore.meisplayer.model.Playlist
import com.nessunafiore.meisplayer.model.Track
import com.nessunafiore.meisplayer.player.PlayerConnection
import com.nessunafiore.meisplayer.skin.LocalMusic
import com.nessunafiore.meisplayer.skin.SkinSwitch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Collator

/** Una lista con las canciones que se pueden oír sin internet. */
data class PhoneList(val list: Playlist, val tracks: List<Track>)

/** Lo que suena y lo que hay para oír en un tema personalizado. Usa siempre el reproductor de este teléfono: con el tema puesto no hay otros dispositivos. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SkinPlayerViewModel(
    private val player: PlayerConnection, private val library: LibraryRepository, private val music: LocalMusic,
    settings: SettingsStore, private val skins: SkinSwitch,
) : ViewModel() {
    val ui = player.ui
    val position = player.position
    val songs: StateFlow<List<Track>> = combine(library.songs, settings.state) { songs, s -> songs.filter { it.folder !in s.excludedFolders }.sortedWith(compareBy(Collator.getInstance()) { it.title }) }
        .flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val albums: StateFlow<List<Group>> = songs.map { it.groupByAlbum() }
        .flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val artists: StateFlow<List<Group>> = songs.map { it.groupByArtist() }
        .flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val lists: StateFlow<List<PhoneList>> = combine(library.playlists, library.version, library.songs) { lists, _, _ -> lists }
        .mapLatest { lists -> lists.map { PhoneList(it, music.of(library.tracksOf(it.id))) }.filter { it.tracks.isNotEmpty() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var winding: Job? = null

    suspend fun guard() = music.guard(player)

    fun rescan() = library.rescan()

    /** Sin nada puesto, empieza por la biblioteca; falso si tampoco hay nada en ella. */
    fun play(): Boolean {
        if (player.ui.value.current != null) { player.play(); return true }
        player.playHere(songs.value)
        return songs.value.isNotEmpty()
    }
    fun pause() = player.pause()
    fun next() = player.next()
    fun previous() = player.previous()
    fun seekTo(share: Float) = player.seekTo((share * player.ui.value.durationMs).toLong())
    fun play(tracks: List<Track>, index: Int) = player.playHere(tracks, index)
    /** Falso si no hay ninguna canción. */
    fun playAllMixed(): Boolean { player.playHere(songs.value, shuffle = true); return songs.value.isNotEmpty() }
    fun mix(on: Boolean) = player.setShuffle(on)
    fun enqueue(tracks: List<Track>) = player.enqueueHere(tracks)
    fun jumpTo(index: Int) = player.jumpTo(index)
    fun remove(index: Int) = player.removeAt(index)
    fun leave() = skins.wear(Skin.NONE)

    /** Rebobinar o adelantar mientras se mantiene la tecla; 0 para parar. */
    fun wind(direction: Int) {
        winding?.cancel()
        if (direction == 0) return
        winding = viewModelScope.launch {
            var at = player.position.value
            while (true) {
                val end = (player.ui.value.durationMs - 1_000).coerceAtLeast(0)
                at = (at + direction * STEP_MS).coerceIn(0, end)
                player.seekTo(at)
                delay(150)
            }
        }
    }

    private companion object { const val STEP_MS = 4_000L }
}

@Composable
fun skinPlayerViewModel() = graphViewModel { SkinPlayerViewModel(player, library, localMusic, settings, skins) }
