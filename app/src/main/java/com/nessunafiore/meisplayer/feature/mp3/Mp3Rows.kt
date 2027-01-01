package com.nessunafiore.meisplayer.feature.mp3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.data.library.Group
import com.nessunafiore.meisplayer.feature.skins.SkinPlayerViewModel
import com.nessunafiore.meisplayer.model.Track

/** Una fila: entra en otra pantalla ([opens]) o hace algo ([run]). [tracks] es lo que se puede añadir a la cola. */
class Row(
    val text: String, val value: String = "", val opens: Page? = null, val cover: String? = null, val color: Mp3Color? = null,
    val playing: Boolean = false, val tracks: List<Track> = emptyList(), val run: () -> Unit = {},
)

/** Filas de una pantalla. [say] enseña un aviso corto. */
@Composable
fun rememberRows(page: Page, vm: SkinPlayerViewModel, mp3: Mp3ViewModel, say: (String) -> Unit): List<Row> {
    val context = LocalContext.current
    fun t(id: Int) = context.resources.getString(id)
    val nav = mp3.nav
    fun songsOf(tracks: List<Track>) = tracks.mapIndexed { i, s ->
        Row(s.title, cover = s.coverUrl, tracks = listOf(s)) { vm.play(tracks, i); nav.openNow() }
    }
    fun groups(all: List<Group>, page: (Group) -> Page) = all.map { Row(it.title, opens = page(it), cover = it.cover, tracks = it.tracks) }
    return when (page) {
        Page.Home -> remember(context) {
            listOf(
                Row(t(R.string.mp3_music), opens = Page.Music),
                Row(t(R.string.common_search), opens = Page.Letters),
                Row(t(R.string.player_queue), opens = Page.Queue),
                Row(t(R.string.player_lyrics)) { nav.openNow(NowMode.LYRICS) },
                Row(t(R.string.mp3_shuffleAll)) { if (vm.playAllMixed()) nav.openNow() else say(t(R.string.cassette_empty)) },
                Row(t(R.string.nav_settings), opens = Page.Settings),
                Row(t(R.string.queue_playing), opens = Page.Now),
                Row(t(R.string.mp3_exit)) { vm.leave() },
            )
        }
        Page.Music -> {
            val lists by vm.lists.collectAsState()
            val artists by vm.artists.collectAsState()
            val albums by vm.albums.collectAsState()
            val songs by vm.songs.collectAsState()
            remember(lists, artists, albums, songs, context) {
                listOf(
                    Row(t(R.string.library_playlists), opens = Page.Lists, cover = lists.firstOrNull()?.tracks?.firstOrNull()?.coverUrl),
                    Row(t(R.string.library_artists), opens = Page.Artists, cover = artists.firstOrNull()?.cover),
                    Row(t(R.string.library_albums), opens = Page.Albums, cover = albums.lastOrNull()?.cover),
                    Row(t(R.string.library_songs), opens = Page.Songs, cover = songs.firstOrNull()?.coverUrl),
                )
            }
        }
        Page.Settings -> {
            val s by mp3.settings.collectAsState()
            val ui by vm.ui.collectAsState()
            fun onOff(on: Boolean) = t(if (on) R.string.mp3_on else R.string.mp3_off)
            listOf(
                Mp3Color.fromKey(s.mp3Color).let { Row(t(R.string.mp3_color), t(it.label), Page.Colors, color = it) },
                Row(t(R.string.player_shuffle), onOff(ui.shuffle)) { vm.mix(!ui.shuffle) },
                Row(t(R.string.mp3_click), onOff(s.mp3Click)) { mp3.click(!s.mp3Click) },
            )
        }
        Page.Colors -> {
            val s by mp3.settings.collectAsState()
            Mp3Color.entries.map { c -> Row(t(c.label), if (c.key == s.mp3Color) "✓" else "", color = c) { mp3.paint(c) } }
        }
        Page.Lists -> {
            val lists by vm.lists.collectAsState()
            remember(lists, context) {
                lists.map {
                    val name = if (it.list.isFavorites) t(R.string.playlists_favorites) else it.list.name
                    Row(name, opens = Page.OfList(it.list.id, name), tracks = it.tracks)
                }
            }
        }
        is Page.OfList -> {
            val lists by vm.lists.collectAsState()
            remember(lists, page) { songsOf(lists.firstOrNull { it.list.id == page.id }?.tracks.orEmpty()) }
        }
        Page.Artists -> {
            val artists by vm.artists.collectAsState()
            remember(artists) { groups(artists) { Page.OfArtist(it.key, it.title) } }
        }
        is Page.OfArtist -> {
            val artists by vm.artists.collectAsState()
            remember(artists, page) { songsOf(artists.firstOrNull { it.key == page.key }?.tracks.orEmpty()) }
        }
        Page.Albums -> {
            val albums by vm.albums.collectAsState()
            remember(albums) { groups(albums) { Page.OfAlbum(it.key, it.title) } }
        }
        is Page.OfAlbum -> {
            val albums by vm.albums.collectAsState()
            remember(albums, page) { songsOf(albums.firstOrNull { it.key == page.key }?.tracks.orEmpty()) }
        }
        Page.Songs -> {
            val songs by vm.songs.collectAsState()
            remember(songs) { songsOf(songs) }
        }
        Page.Letters -> {
            val songs by vm.songs.collectAsState()
            remember(songs) { songs.groupingBy { initialOf(it.title) }.eachCount().toSortedMap().map { (c, n) -> Row(c, "$n", Page.Letter(c)) } }
        }
        is Page.Letter -> {
            val songs by vm.songs.collectAsState()
            remember(songs, page) { songsOf(songs.filter { initialOf(it.title) == page.initial }) }
        }
        Page.Queue -> {
            val ui by vm.ui.collectAsState()
            remember(ui.queue, ui.index) {
                ui.queue.mapIndexed { i, s -> Row(s.title, playing = i == ui.index, tracks = listOf(s)) { vm.jumpTo(i); nav.openNow() } }
            }
        }
        Page.Now -> emptyList()
    }
}

@Composable
fun titleOf(page: Page): String {
    val context = LocalContext.current
    fun t(id: Int) = context.resources.getString(id)
    return when (page) {
        Page.Home -> t(R.string.app_name)
        Page.Music -> t(R.string.mp3_music)
        Page.Settings -> t(R.string.nav_settings)
        Page.Colors -> t(R.string.mp3_color)
        Page.Lists -> t(R.string.library_playlists)
        Page.Artists -> t(R.string.library_artists)
        Page.Albums -> t(R.string.library_albums)
        Page.Songs -> t(R.string.library_songs)
        Page.Letters -> t(R.string.common_search)
        Page.Queue -> t(R.string.player_queue)
        Page.Now -> t(R.string.queue_playing)
        is Page.OfList -> page.name
        is Page.OfArtist -> page.name
        is Page.OfAlbum -> page.name
        is Page.Letter -> context.resources.getString(R.string.mp3_letter, page.initial)
    }
}
