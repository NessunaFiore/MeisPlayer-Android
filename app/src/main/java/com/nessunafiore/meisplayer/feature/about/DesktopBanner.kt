package com.nessunafiore.meisplayer.feature.about

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.Space

private const val WEB_URL = "https://meisplayer.pages.dev/"

/** Presenta la versión de PC; al tocarlo se abre la web en el navegador. */
@Composable
fun DesktopBanner() {
    val context = LocalContext.current
    val p = Meis.palette
    val open = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(WEB_URL))) }; Unit }
    Row(
        Modifier.fillMaxWidth().height(126.dp).clip(Radius.lg).background(p.surfaceRaised).clickable(onClick = open),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(180.dp).fillMaxHeight()) {
            Image(painterResource(R.drawable.promo_desktop), null, Modifier.fillMaxSize(), alignment = Alignment.CenterStart, contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0.7f to Color.Transparent, 1f to p.surfaceRaised)))
        }
        Column(Modifier.weight(1f).padding(end = Space.s3), verticalArrangement = Arrangement.spacedBy(Space.s1)) {
            Text(stringResource(R.string.about_desktopTitle), style = MaterialTheme.typography.titleMedium, color = p.text)
            Text(stringResource(R.string.about_desktopText), style = MaterialTheme.typography.bodySmall, color = p.textMuted)
        }
    }
}
