package com.nessunafiore.meisplayer.feature.cassette

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.core.util.formatDuration
import com.nessunafiore.meisplayer.model.Track

/** Lo que se puede hacer con una cinta sin ponerla. */
class RowAction(val icon: ImageVector, val label: String, val run: () -> Unit)

@Composable
fun TrackRow(track: Track, now: Boolean, onClick: () -> Unit, action: RowAction?) {
    val info = listOf(track.album, formatDuration(track.durationMs)).filter { it.isNotBlank() }.joinToString(" · ")
    TapeRow(track.coverUrl, track.title, track.artist, info, now, onClick, action)
}

/** Un casete con su portada y los datos al lado. */
@Composable
fun TapeRow(cover: String?, title: String, artist: String, info: String, now: Boolean, onClick: () -> Unit, action: RowAction?) {
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(if (now) Color(0x2E000000) else Color.Transparent).clickable(onClick = onClick).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Tape(cover, title, artist, 124.dp)
            Column(Modifier.weight(1f)) {
                Text(title, style = Deck.engraved, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (artist.isNotBlank()) Text(artist, style = Deck.engraved, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(info, style = Deck.engraved, color = Deck.soft, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (action != null) IconButton(action.run, Modifier.size(44.dp)) { Icon(action.icon, action.label, Modifier.size(22.dp), tint = Deck.ink) }
    }
}
