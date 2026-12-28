package com.nessunafiore.meisplayer.feature.about

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.LocalGraph
import com.nessunafiore.meisplayer.core.ui.PageTitle
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.SurfaceCard
import com.nessunafiore.meisplayer.update.UpdateState
import kotlinx.coroutines.delay

private const val KOFI_URL = "https://ko-fi.com/xannystar"

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AboutScreen() {
    val g = LocalGraph.current
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    var ytdlp by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { ytdlp = runCatching { g.python.ytdlpVersion() }.getOrNull() }
    val update by g.updater.state.collectAsState()
    val updateCard = remember { BringIntoViewRequester() }
    // Con una versión nueva, baja solo hasta el botón Actualizar; espera a que la pantalla termine de entrar.
    val ready = update is UpdateState.Available
    LaunchedEffect(ready, ytdlp) { if (ready) { delay(300); updateCard.bringIntoView() } }
    val p = Meis.palette
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = Space.s4)) {
        PageTitle(stringResource(R.string.nav_about))
        Column(Modifier.padding(horizontal = Space.s4), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Space.s3)) {
            SurfaceCard {
                Text("MeisPlayer", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = p.accent)
                Text(stringResource(R.string.about_version, version), color = p.text)
                ytdlp?.let { Text("yt-dlp $it", color = p.textMuted) }
                Text(stringResource(R.string.about_android), color = p.textMuted)
                Text(stringResource(R.string.about_dedication), color = p.text)
            }
            SurfaceCard {
                Text(stringResource(R.string.support_title), style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = p.text)
                Text(stringResource(R.string.support_text), color = p.textMuted)
                PillButton(stringResource(R.string.support_kofi), { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(KOFI_URL))) } }, primary = true, leading = { Image(painterResource(R.drawable.ic_kofi), null, Modifier.size(30.dp, 24.dp)) })
                Text(stringResource(R.string.about_licenses), color = p.textMuted, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            }
            Box(Modifier.bringIntoViewRequester(updateCard)) { UpdateCard() }
            DesktopBanner()
        }
    }
}
