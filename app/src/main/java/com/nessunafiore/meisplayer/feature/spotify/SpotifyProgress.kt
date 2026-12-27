package com.nessunafiore.meisplayer.feature.spotify

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.spotify.SpotifyImporter

/** Cuántas canciones de la lista van. */
@Composable
fun SpotifyProgress(progress: SpotifyImporter.Progress, modifier: Modifier = Modifier) = Column(modifier) {
    Text(stringResource(R.string.spotify_importing, progress.name, progress.done.toString(), progress.total.toString()), color = Meis.palette.accent)
    LinearProgressIndicator(
        progress = { if (progress.total > 0) progress.done.toFloat() / progress.total else 0f }, color = Meis.palette.accent, trackColor = Meis.palette.track,
        modifier = Modifier.fillMaxWidth().padding(vertical = Space.s2),
    )
}
