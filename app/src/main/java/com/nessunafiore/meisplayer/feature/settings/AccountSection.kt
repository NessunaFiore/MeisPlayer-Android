package com.nessunafiore.meisplayer.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import com.nessunafiore.meisplayer.feature.account.ProfileList
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.feature.shell.Route

/** Cuenta de YouTube Music (opcional) y selección de perfil, como en el escritorio. */
@Composable
fun AccountSection(nav: NavState) {
    val g = LocalGraph.current
    val settings by g.settings.state.collectAsState()
    val account by g.account.state.collectAsState()
    val p = Meis.palette
    SurfaceCard {
        Text(stringResource(R.string.settings_account), style = MaterialTheme.typography.titleLarge, color = p.text)
        if (!account.connected) {
            Text(stringResource(R.string.settings_cookiesHint), color = p.textMuted)
            PillButton(stringResource(R.string.settings_cookies), { nav.push(Route.Login) }, primary = true)
        } else {
            val name = account.profile?.name
            Text(if (name != null) stringResource(R.string.account_connected, name) else stringResource(R.string.settings_cookiesOn), color = p.success)
            if (account.profiles.isNotEmpty()) {
                Text(stringResource(R.string.account_profile), style = MaterialTheme.typography.titleMedium, color = p.text)
                ProfileList(account.profiles, account.profile?.id, g.account::select)
            }
            if (account.loading && account.profiles.isEmpty()) Text(stringResource(R.string.account_loadingProfiles), color = p.textMuted)
            if (account.failed) {
                Text(stringResource(R.string.account_profilesFailed), color = p.textMuted)
                FlowChips {
                    PillButton(stringResource(R.string.state_retry), g.account::loadProfiles, primary = true)
                    PillButton(stringResource(R.string.settings_cookies), { nav.push(Route.Login) })
                }
            }
            ToggleRow(stringResource(R.string.settings_youtubeHistory), settings.youtubeHistory) { v -> g.settings.update { it.copy(youtubeHistory = v) } }
            Text(stringResource(R.string.settings_youtubeHistoryHint), color = p.textMuted, style = MaterialTheme.typography.bodySmall)
            PillButton(stringResource(R.string.settings_cookiesRemove), g.account::signOut)
        }
        Text(stringResource(R.string.account_terms), color = p.textMuted, style = MaterialTheme.typography.bodySmall)
    }
}
