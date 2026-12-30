package com.nessunafiore.meisplayer.feature.wrapped

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.Cover
import com.nessunafiore.meisplayer.wrapped.TriviaOption
import com.nessunafiore.meisplayer.wrapped.WrappedSummary
import com.nessunafiore.meisplayer.wrapped.WrappedTrivia

@Composable
fun SlideIntro(label: String, isAnnual: Boolean) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, fontSize = if (isAnnual) 68.sp else 40.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center)
        Text(
            stringResource(if (isAnnual) R.string.wrapped_yourYear else R.string.wrapped_seasonTitle),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(if (isAnnual) R.string.wrapped_introSub else R.string.wrapped_seasonSub, label),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.82f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SlideMinutes(s: WrappedSummary) {
    val hours = (s.totalMinutes / 60).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.wrapped_timeKicker).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFBAE6FD))
        Text(s.totalMinutes.toString(), fontSize = 60.sp, fontWeight = FontWeight.Black, color = Color.White)
        Text(stringResource(R.string.wrapped_minutesLabel), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
        Text(stringResource(R.string.wrapped_hoursLine, hours.toString(), s.totalPlays.toString()), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatBox(stringResource(R.string.library_artists), s.distinctArtists.toString(), Modifier.weight(1f))
            StatBox(stringResource(R.string.library_songs), s.distinctSongs.toString(), Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(Color(0x66000000)).border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(18.dp)).padding(14.dp)) {
        Text(label, fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f))
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
    }
}

@Composable
fun SlideTrivia(
    badge: String,
    question: String,
    hint: String,
    trivia: WrappedTrivia,
    answer: String?,
    roundCover: Boolean,
    rightMsg: String,
    wrongMsg: String,
    continueLabel: String,
    onPick: (String) -> Unit,
    onContinue: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(badge.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFBCFE8))
        Text(question, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
        trivia.options.forEach { opt ->
            TriviaRow(opt, roundCover, answer, trivia.correctId, onPick)
        }
        if (answer != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                if (answer == trivia.correctId) rightMsg else wrongMsg,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onContinue,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEC4899), contentColor = Color.White),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text(continueLabel, fontWeight = FontWeight.Bold) }
        } else {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun TriviaRow(opt: TriviaOption, round: Boolean, answer: String?, correctId: String, onPick: (String) -> Unit) {
    val bg = when {
        answer == null -> Color(0x5A000000)
        opt.id == correctId -> Color(0x5510B981)
        opt.id == answer -> Color(0x55F43F5E)
        else -> Color(0x33000000)
    }
    val stroke = when {
        answer == null -> Color(0x33FFFFFF)
        opt.id == correctId -> Color(0xFF34D399)
        opt.id == answer -> Color(0xFFFB7185)
        else -> Color(0x18FFFFFF)
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(bg).border(1.dp, stroke, RoundedCornerShape(18.dp))
            .clickable(enabled = answer == null) { onPick(opt.id) }.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Cover(opt.coverUrl, 48.dp, shape = if (round) CircleShape else RoundedCornerShape(10.dp))
        Column(Modifier.weight(1f)) {
            Text(opt.title, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (opt.subtitle.isNotBlank()) Text(opt.subtitle, fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun SlideTopArtist(s: WrappedSummary) {
    val top = s.topArtists.firstOrNull() ?: return
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.wrapped_artist1Kicker, s.year.toString()).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF9A8D4))
        Cover(top.sample.coverUrl, 176.dp, Modifier.border(2.dp, Color(0xFFF472B6), CircleShape), CircleShape)
        Text(top.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center)
        Text(stringResource(R.string.wrapped_playsYear, top.plays.toString()), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
    }
}

@Composable
fun SlideTop5Artists(s: WrappedSummary) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.wrapped_favKicker).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF99F6E4))
        Text(stringResource(R.string.wrapped_topArtists), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
        s.topArtists.forEachIndexed { i, a ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0x55000000)).border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(16.dp)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("${i + 1}", fontWeight = FontWeight.Black, color = if (i == 0) Color(0xFF99F6E4) else Color.White.copy(alpha = 0.65f), modifier = Modifier.width(20.dp), textAlign = TextAlign.Center)
                Cover(a.sample.coverUrl, 44.dp, shape = CircleShape)
                Column(Modifier.weight(1f)) {
                    Text(a.name, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.wrapped_playsShort, a.plays.toString()), fontSize = 12.sp, color = Color.White.copy(alpha = 0.75f))
                }
            }
        }
    }
}

@Composable
fun SlideTopSongs(s: WrappedSummary) {
    val first = s.topSongs.firstOrNull() ?: return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Cover(first.track.coverUrl, 76.dp, Modifier.border(2.dp, Color(0xFFF472B6), RoundedCornerShape(16.dp)), RoundedCornerShape(16.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.wrapped_song1Kicker, first.plays.toString()).uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF9A8D4))
                Text(first.track.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(first.track.artist, fontSize = 13.sp, color = Color.White.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        s.topSongs.forEachIndexed { i, item ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x66000000)).border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(14.dp)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("${i + 1}", fontWeight = FontWeight.Black, color = if (i == 0) Color(0xFFF9A8D4) else Color.White.copy(alpha = 0.6f), modifier = Modifier.width(18.dp), textAlign = TextAlign.Center)
                Cover(item.track.coverUrl, 38.dp, shape = RoundedCornerShape(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.track.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.track.artist, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("${item.plays}×", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.75f))
            }
        }
    }
}

@Composable
fun SlideSummary(s: WrappedSummary, onSaveAndPlay: () -> Unit, onShare: () -> Unit) {
    val top = s.topArtists.firstOrNull()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0x78000000)).border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(24.dp)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Cover(top?.sample?.coverUrl ?: s.topSongs.firstOrNull()?.track?.coverUrl, 64.dp, Modifier.border(2.dp, Color(0xFFF472B6), RoundedCornerShape(16.dp)), RoundedCornerShape(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("WRAPPED ${s.year}", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color(0xFFF9A8D4))
                    Text(top?.name ?: stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${s.totalMinutes} min · ${s.totalPlays} rep.", fontSize = 12.sp, color = Color.White.copy(alpha = 0.78f))
                }
            }
            HorizontalDivider(color = Color(0x26FFFFFF))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.wrapped_topArtists).uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF9A8D4))
                    s.topArtists.take(5).forEachIndexed { i, a ->
                        Text("${i + 1}. ${a.name}", fontSize = 12.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.wrapped_topSongs).uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF9A8D4))
                    s.topSongs.take(5).forEachIndexed { i, item ->
                        Text("${i + 1}. ${item.track.title}", fontSize = 12.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            HorizontalDivider(color = Color(0x20FFFFFF))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.app_name), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.85f))
                Text("meisplayer.pages.dev", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
            }
        }
        Button(
            onClick = onSaveAndPlay,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEC4899), contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(46.dp),
        ) { Text(stringResource(R.string.wrapped_saveAndPlay, s.year.toString()), fontWeight = FontWeight.Bold) }
        OutlinedButton(
            onClick = onShare,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(44.dp),
        ) { Text(stringResource(R.string.wrapped_share), fontWeight = FontWeight.SemiBold) }
    }
}
