package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.i18n.Language
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.Ellipsis
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import com.nessunafiore.meisplayer.feature.about.AppCard
import com.nessunafiore.meisplayer.feature.account.accountViewModel
import com.nessunafiore.meisplayer.feature.link.LinkSection
import com.nessunafiore.meisplayer.feature.link.linkViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route
import com.nessunafiore.meisplayer.feature.sync.SyncSection

/** Configuración: la app y su versión arriba y, debajo, una fila por sección con lo que hay elegido. */
@Composable
fun SettingsScreen(nav: NavState) {
    val s by settingsViewModel().state.collectAsState()
    val account by accountViewModel().state.collectAsState()
    val link by linkViewModel().state.collectAsState()
    val open: (SettingsPage) -> Unit = { nav.push(Route.SettingsSection(it)) }
    SettingsColumn {
        AppCard { nav.push(Route.About) }
        SurfaceCard {
            PageRow(SettingsPage.APPEARANCE, stringResource(themeLabel(s.themeId)), open)
            PageRow(SettingsPage.LANGUAGE, (s.language ?: Language.ES).nativeName, open)
            SettingsRow(Icons.Rounded.Equalizer, stringResource(R.string.settings_equalizer)) { nav.push(Route.Equalizer) }
        }
        SurfaceCard {
            PageRow(SettingsPage.YOUTUBE, if (!account.connected) stringResource(R.string.settings_cookiesOff) else account.profile?.name ?: stringResource(R.string.settings_cookiesOn), open)
            PageRow(SettingsPage.SPOTIFY, null, open)
            PageRow(SettingsPage.LINK, link.pcName?.takeIf { link.paired }, open)
        }
        SurfaceCard {
            PageRow(SettingsPage.PRIVACY, null, open)
            PageRow(SettingsPage.STORAGE, null, open)
        }
    }
}

/** Una sección abierta; su nombre va en el encabezado. */
@Composable
fun SettingsSectionScreen(page: SettingsPage, nav: NavState, onLanguageChanged: () -> Unit) {
    // Su lista se desplaza sola para poder ordenarla.
    if (page == SettingsPage.NAVIGATION) NavigationSection() else SettingsColumn { Section(page, nav, onLanguageChanged) }
}

@Composable
private fun Section(page: SettingsPage, nav: NavState, onLanguageChanged: () -> Unit) {
    when (page) {
        SettingsPage.APPEARANCE -> {
            ThemeSection()
            SurfaceCard { PageRow(SettingsPage.NAVIGATION, null) { nav.push(Route.SettingsSection(it)) } }
        }
        SettingsPage.NAVIGATION -> Unit
        SettingsPage.LANGUAGE -> LanguageSection(onLanguageChanged)
        SettingsPage.YOUTUBE -> AccountSection(nav)
        SettingsPage.SPOTIFY -> SpotifySection(nav)
        SettingsPage.LINK -> {
            LinkSection()
            SyncSection()
        }
        SettingsPage.PRIVACY -> PrivacySection()
        SettingsPage.STORAGE -> StorageSection()
    }
}

@Composable
private fun SettingsColumn(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = Space.s4, end = Space.s4, top = Space.s2, bottom = Space.s6),
        verticalArrangement = Arrangement.spacedBy(Space.s4),
    ) { content() }
}

@Composable
private fun PageRow(page: SettingsPage, value: String?, onOpen: (SettingsPage) -> Unit) = SettingsRow(page.icon, stringResource(page.title), value) { onOpen(page) }

/** Fila que abre otra pantalla, con lo que hay elegido debajo del nombre. */
@Composable
fun SettingsRow(icon: ImageVector, label: String, value: String? = null, onClick: () -> Unit) {
    val p = Meis.palette
    Row(
        Modifier.fillMaxWidth().clip(Radius.md).clickable(onClick = onClick).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3),
    ) {
        Box(Modifier.size(38.dp).background(p.surfaceRaised, Radius.md), Alignment.Center) { Icon(icon, null, tint = p.accent, modifier = Modifier.size(22.dp)) }
        Column(Modifier.weight(1f)) {
            Text(label, color = p.text, style = MaterialTheme.typography.titleMedium)
            if (value != null) Ellipsis(value, color = p.textMuted)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = p.textMuted)
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = Meis.palette
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = p.text, modifier = Modifier.weight(1f))
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent, uncheckedTrackColor = p.track, uncheckedBorderColor = p.border))
    }
}

/** Fila de chips que salta de línea. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FlowChips(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalArrangement = Arrangement.spacedBy(Space.s2),
    ) { content() }
}
