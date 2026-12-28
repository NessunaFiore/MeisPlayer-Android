package com.nessunafiore.meisplayer.feature.shell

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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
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

/** Cabecera: foto del canal elegido (o la marca, sin cuenta) a la izquierda en la raíz (o flecha atrás en pantallas internas) y botones redondos de búsqueda y ajustes. */
@Composable
fun TopBar(nav: NavState) {
    val p = Meis.palette
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Space.s4, vertical = Space.s2),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        if (nav.stack.isNotEmpty()) {
            RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.common_back)) { nav.pop() }
            Box(Modifier.weight(1f))
        } else {
            val account by accountViewModel().state.collectAsState()
            val photo = account.profile?.photo
            if (photo != null) Cover(photo, 36.dp, Modifier.border(1.5.dp, p.accent, CircleShape).clickable { nav.push(Route.Settings) }, CircleShape)
            else Box(Modifier.size(34.dp).clip(CircleShape).background(p.accent), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MusicNote, null, tint = p.onAccent, modifier = Modifier.size(20.dp))
            }
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, color = p.text, modifier = Modifier.weight(1f).padding(start = Space.s1))
        }
        if (nav.top != Route.Search) RoundIcon(Icons.Rounded.Search, stringResource(R.string.common_search)) { nav.push(Route.Search) }
        if (nav.top != Route.Settings) RoundIcon(Icons.Rounded.Settings, stringResource(R.string.nav_settings)) { nav.push(Route.Settings) }
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    val p = Meis.palette
    IconBtn(icon, description, onClick, Modifier.background(p.surface, CircleShape).border(1.dp, p.border, CircleShape), size = 42.dp)
}

private data class TabSpec(val tab: Tab, val icon: ImageVector, val label: Int)

private val tabs = listOf(
    TabSpec(Tab.EXPLORE, Icons.Rounded.Explore, R.string.nav_explore),
    TabSpec(Tab.LIBRARY, Icons.Rounded.LibraryMusic, R.string.nav_library),
    TabSpec(Tab.KARAOKE, Icons.Rounded.Mic, R.string.nav_lyrics),
    TabSpec(Tab.DOWNLOADS, Icons.Rounded.Download, R.string.nav_downloads),
)

/** Barra inferior flotante en forma de píldora; la pestaña activa se expande con su nombre. */
@Composable
fun BottomBar(nav: NavState) {
    val p = Meis.palette
    val shape = RoundedCornerShape(26.dp)
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Space.s4, vertical = Space.s2)
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape).background(p.surfaceRaised).border(1.dp, p.border, shape).padding(horizontal = Space.s2, vertical = Space.s1),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        for (t in tabs) NavItem(t, nav.tab == t.tab && nav.stack.isEmpty()) { nav.select(t.tab) }
    }
}

@Composable
private fun NavItem(t: TabSpec, selected: Boolean, onClick: () -> Unit) {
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
