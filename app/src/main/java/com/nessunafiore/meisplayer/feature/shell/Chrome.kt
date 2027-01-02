package com.nessunafiore.meisplayer.feature.shell

import com.nessunafiore.meisplayer.feature.library.libraryState
import com.nessunafiore.meisplayer.feature.library.GroupKind
import com.nessunafiore.meisplayer.core.ui.SearchField
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.nessunafiore.meisplayer.core.ui.Marquee
import com.nessunafiore.meisplayer.feature.library.ListSource
import com.nessunafiore.meisplayer.feature.search.SearchBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import com.nessunafiore.meisplayer.feature.settings.settingsViewModel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.pressScale
import com.nessunafiore.meisplayer.feature.account.accountViewModel

/**
 * Encabezado según la pantalla: en las pestañas, la cuenta (o la marca), el nombre y los botones de búsqueda y ajustes; en las
 * internas, volver y su nombre; en Buscar, volver y el campo de búsqueda. Va dentro de cada pantalla: así entra y sale con ella.
 */
@Composable
fun TopBar(nav: NavState, top: Route?, tab: Tab) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Space.s4, vertical = Space.s2),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        if (top == null) Brand(nav) else RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.common_back)) { nav.pop() }
        if (top == Route.Search) { SearchBar(nav, Modifier.weight(1f)); return@Row }
        if (top == Route.LibrarySearch) {
            val library = libraryState()
            SearchField(library.query, { library.query = it }, stringResource(R.string.library_search), Modifier.weight(1f))
            return@Row
        }
        Marquee(
            stringResource(if (top != null) top.title() else if (tab == Tab.EXPLORE) R.string.app_name else tab.label),
            Modifier.weight(1f).padding(start = Space.s1).semantics { heading() }, style = MaterialTheme.typography.headlineMedium,
        )
        if (top != null && top.inSettings()) return@Row
        if (top == null && tab == Tab.LIBRARY) { LibraryActions(nav); return@Row }
        RoundIcon(Icons.Rounded.Search, stringResource(R.string.common_search)) { nav.push(Route.Search) }
        RoundIcon(Icons.Rounded.Settings, stringResource(R.string.nav_settings)) { nav.push(Route.Settings) }
    }
}

/** En la biblioteca: buscar dentro de ella, crear una playlist y cambiar entre lista y cuadrícula. */
@Composable
private fun LibraryActions(nav: NavState) {
    val library = libraryState()
    val prefs = settingsViewModel()
    val settings by prefs.state.collectAsState()
    RoundIcon(Icons.Rounded.Search, stringResource(R.string.library_search)) { library.query = ""; nav.push(Route.LibrarySearch) }
    RoundIcon(Icons.Rounded.Add, stringResource(R.string.playlists_create)) { library.creating = true }
    RoundIcon(
        if (settings.libraryGrid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
        stringResource(if (settings.libraryGrid) R.string.library_viewList else R.string.library_viewGrid),
    ) { prefs.update { it.copy(libraryGrid = !it.libraryGrid) } }
}

/** La foto del canal elegido o, sin cuenta, la marca; las dos abren Configuración. */
@Composable
private fun Brand(nav: NavState) {
    val p = Meis.palette
    val account by accountViewModel().state.collectAsState()
    val photo = account.profile?.photo
    val open = Modifier.clip(CircleShape).clickable(onClickLabel = stringResource(R.string.nav_settings)) { nav.push(Route.Settings) }
    if (photo != null) Cover(photo, 36.dp, open.border(1.5.dp, p.accent, CircleShape), CircleShape)
    else Box(open.size(36.dp).background(p.accent), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.MusicNote, null, tint = p.onAccent, modifier = Modifier.size(20.dp))
    }
}

/** En artistas, álbumes y listas el nombre propio ya va en la portada de la página; aquí, qué es. */
@StringRes
private fun Route.title(): Int = when (this) {
    Route.Search -> R.string.common_search
    Route.Settings -> R.string.nav_settings
    is Route.SettingsSection -> page.title
    Route.About -> R.string.nav_about
    Route.Equalizer -> R.string.settings_equalizer
    Route.Login -> R.string.settings_cookies
    Route.Spotify -> R.string.spotify_title
    is Route.Artist -> R.string.table_artist
    is Route.Collection -> ListSource.Remote(browseId, title).let { if (it.isArtist) R.string.table_artist else if (it.isAlbum) R.string.table_album else R.string.library_playlists }
    is Route.PlaylistDetail -> if (album) R.string.table_album else R.string.library_playlists
    is Route.Auto -> R.string.library_playlists
    is Route.LocalGroup -> when (kind) { GroupKind.ALBUM -> R.string.table_album; GroupKind.ARTIST -> R.string.table_artist; GroupKind.FOLDER -> R.string.library_device }
    Route.LibrarySearch -> R.string.library_search
}

/** Dentro de Configuración solo hace falta volver. */
private fun Route.inSettings() = when (this) {
    Route.Settings, is Route.SettingsSection, Route.About, Route.Equalizer, Route.Login -> true
    else -> false
}

@Composable
private fun RoundIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    val p = Meis.palette
    IconBtn(icon, description, onClick, Modifier.background(p.surfaceRaised, CircleShape), size = 42.dp)
}

/** Barra inferior flotante en forma de píldora; la pestaña activa se expande con su nombre. Cuáles salen y en qué orden se elige en Apariencia. */
@Composable
fun BottomBar(nav: NavState) {
    val settings by settingsViewModel().state.collectAsState()
    val tabs = visibleTabs(settings.navOrder, settings.navHidden)
    // Si se oculta la pestaña que quedó debajo, al volver se sale a Explorar.
    LaunchedEffect(tabs) { if (nav.tab !in tabs) nav.tab = Tab.EXPLORE }
    val p = Meis.palette
    val shape = RoundedCornerShape(26.dp)
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Space.s4, vertical = Space.s2)
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape).background(p.surfaceRaised).border(1.dp, p.border, shape).padding(horizontal = Space.s2, vertical = Space.s1),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        for (t in tabs) key(t) { NavItem(t, nav.tab == t && nav.stack.isEmpty()) { nav.select(t) } }
    }
}

@Composable
private fun NavItem(t: Tab, selected: Boolean, onClick: () -> Unit) {
    val p = Meis.palette
    val src = remember { MutableInteractionSource() }
    val bg by animateColorAsState(if (selected) p.selected else Color.Transparent, label = "navbg")
    val fg by animateColorAsState(if (selected) p.accent else p.textMuted, label = "navfg")
    Row(
        Modifier.pressScale(src).clip(RoundedCornerShape(22.dp)).background(bg).clickable(src, null, onClick = onClick)
            .padding(horizontal = if (selected) 16.dp else 14.dp, vertical = 11.dp).animateContentSize(spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(t.icon, stringResource(t.label), tint = fg, modifier = Modifier.size(22.dp))
        AnimatedVisibility(selected, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
            Text(stringResource(t.label), color = p.onSelected, style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
        }
    }
}
