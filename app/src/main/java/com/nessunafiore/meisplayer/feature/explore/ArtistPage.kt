package com.nessunafiore.meisplayer.feature.explore

import com.nessunafiore.meisplayer.feature.pins.pinOf
import com.nessunafiore.meisplayer.feature.pins.PinButton
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.feature.library.ListMenu
import com.nessunafiore.meisplayer.feature.library.ListSource
import com.nessunafiore.meisplayer.feature.player.TrackList
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.settings.FlowChips
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.streaming.source.MusicCollection
import kotlinx.coroutines.launch

private val DiscSize = 120.dp
private val PhotoSize = 84.dp
/** Tan pequeña que al ampliarla ya sale borrosa: Android 11 y anteriores no saben difuminar. */
private const val BLURRED_PX = 24
private const val BIO_LINES = 2

/** Portada, foto, nombre, biografía si la hay, las más escuchadas y los discos. */
@Composable
fun ArtistPage(id: String, artist: MusicCollection, name: String, photo: String?, banner: String?, nav: NavState) {
    val player = playerViewModel()
    var menu by remember { mutableStateOf<ListSource?>(null) }
    val pin = pinOf(ListSource.Remote(id, name, photo ?: artist.cover))
    TrackList(artist.tracks, Modifier.fillMaxSize(), numbered = true, header = {
        item { Hero(name, photo ?: artist.cover, banner) }
        artist.about.biography?.let { bio -> item { Biography(bio) } }
        if (artist.tracks.isEmpty()) item { Box(Modifier.padding(horizontal = Space.s4)) { PinButton(pin) } }
        if (artist.tracks.isNotEmpty()) item {
            Box(Modifier.padding(horizontal = Space.s4)) { FlowChips {
                PillButton(stringResource(R.string.explore_playAll), { player.playTracks(artist.tracks) }, icon = Icons.Rounded.PlayArrow, primary = true)
                PillButton(stringResource(R.string.library_shuffle), { player.playTracks(artist.tracks, shuffle = true) }, icon = Icons.Rounded.Shuffle)
                PinButton(pin)
            } }
            SectionHeader(stringResource(R.string.explore_topSongs))
        }
    }, footer = {
        items(artist.shelves, contentType = { "shelf" }) { shelf ->
            SectionHeader(shelf.title)
            Carousel {
                items(shelf.cards, contentType = { "card" }) { d ->
                    val disc = ListSource.Remote(d.browseId.orEmpty(), d.title, d.cover, name)
                    CardView(d.title, d.subtitle, d.cover, DiscSize, CardKind.of(d), onLong = { menu = disc }) { nav.push(Route.Collection(disc.browseId, disc.title)) }
                }
            }
        }
    })
    menu?.let { ListMenu(it) { menu = null } }
}

/** Sin portada propia, el fondo es la foto difuminada. Reutilizable para artistas, álbumes y listas. */
@Composable
fun Hero(name: String, photo: String?, banner: String? = null, round: Boolean = true) {
    val p = Meis.palette
    val shape = if (round) CircleShape else Radius.md
    Box(Modifier.fillMaxWidth().aspectRatio(1.7f).clipToBounds().background(p.surface)) {
        if (banner != null) AsyncImage(banner, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else if (photo != null) AsyncImage(
            ImageRequest.Builder(LocalContext.current).data(photo).size(BLURRED_PX).build(), null, Modifier.fillMaxSize().blur(24.dp), contentScale = ContentScale.Crop,
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.15f to Color.Transparent, 0.6f to p.bg.copy(alpha = 0.55f), 1f to p.bg)))
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s3),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3),
        ) {
            Cover(photo, PhotoSize, Modifier.border(2.dp, p.bg, shape), shape)
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge, color = p.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Se abre y se cierra tocando cualquier parte; al cerrarla se vuelve a su comienzo. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Biography(text: String) {
    val p = Meis.palette
    var open by remember(text) { mutableStateOf(false) }
    var long by remember(text) { mutableStateOf(false) }
    val start = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val toggle: () -> Unit = {
        if (open) scope.launch { start.bringIntoView(Rect(0f, 0f, 1f, 1f)); open = false } else open = true
    }
    Column(Modifier.fillMaxWidth().bringIntoViewRequester(start).clickable(enabled = long, onClick = toggle).padding(horizontal = Space.s4, vertical = Space.s2).animateContentSize()) {
        Text(
            text, style = MaterialTheme.typography.bodyMedium, color = p.textMuted, overflow = TextOverflow.Ellipsis, maxLines = if (open) Int.MAX_VALUE else BIO_LINES,
            onTextLayout = { if (!open) long = it.hasVisualOverflow },
        )
        if (long) Text(stringResource(if (open) R.string.artist_less else R.string.artist_more), style = MaterialTheme.typography.labelLarge, color = p.text, modifier = Modifier.padding(top = Space.s1))
    }
}
