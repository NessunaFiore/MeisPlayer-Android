package com.nessunafiore.meisplayer.feature.cassette

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.feature.skins.ScreenBars
import com.nessunafiore.meisplayer.feature.skins.SkinPlayerViewModel
import com.nessunafiore.meisplayer.feature.skins.rememberMusicAccess
import com.nessunafiore.meisplayer.feature.skins.skinPlayerViewModel
import kotlinx.coroutines.delay
import kotlin.math.min

/** Medidas del aparato: se dibuja siempre de 360 de ancho y se agranda entero hasta llenar la pantalla. */
private const val WIDTH = 360f
private const val SHORTEST = 560f
private const val NOTICE_MS = 1_700L

/** Tema Casete: una grabadora que reproduce la música del teléfono. */
@Composable
fun CassetteScreen() {
    val vm = skinPlayerViewModel()
    LaunchedEffect(Unit) { vm.guard() }
    ScreenBars(darkTop = true, darkBottom = false)
    val art = rememberArt()
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val outside = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screen = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val top = insets.getTop(outside).toFloat()
        val bottom = insets.getBottom(outside).toFloat()
        val density = min(screen.width / WIDTH, (screen.height - top - bottom) / SHORTEST)
        Box(Modifier.fillMaxSize().metal(art.plate, screen))
        CompositionLocalProvider(LocalArt provides art, LocalDensity provides Density(density, outside.fontScale.coerceIn(0.9f, 1.15f))) {
            val origin = Offset((screen.width - WIDTH * density) / 2, 0f)
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height((bottom / density + 102).dp).background(Deck.dark))
            Recorder(vm, screen, origin, (top / density).dp, (bottom / density).dp, Modifier.align(Alignment.TopCenter).width(WIDTH.dp).fillMaxHeight())
        }
    }
}

@Composable
private fun Recorder(
    vm: SkinPlayerViewModel, screen: Size, origin: Offset, top: androidx.compose.ui.unit.Dp, bottom: androidx.compose.ui.unit.Dp, modifier: Modifier,
) {
    val ui by vm.ui.collectAsState()
    val position = vm.position.collectAsState()
    var tapes by rememberSaveable { mutableStateOf(false) }
    var lyrics by rememberSaveable { mutableStateOf(false) }
    /** -1 rebobina, 1 adelanta, mientras se mantiene la tecla. */
    var winding by remember { mutableIntStateOf(0) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notice) { if (notice != null) { delay(NOTICE_MS); notice = null } }
    BackHandler(tapes) { tapes = false }
    val access = rememberMusicAccess(vm::rescan)
    val empty = stringResource(R.string.cassette_empty)

    val sounds = rememberKeySounds()
    val lid = rememberLid(ui.current)
    val angle = rememberSpin(if (winding != 0) -600f * winding else if (ui.isPlaying) -106f else 0f)
    val progress = { if (ui.durationMs > 0) (position.value.toFloat() / ui.durationMs).coerceIn(0f, 1f) else 0f }
    val toggleTapes = { sounds.play(KeySound.TAPES); tapes = !tapes }
    val wind: (Int) -> Unit = { winding = it; vm.wind(it) }

    CompositionLocalProvider(LocalToast provides { notice = it }) {
        Box(modifier) {
            Column(Modifier.fillMaxSize().padding(top = top, bottom = bottom)) {
                Spacer(Modifier.height(50.dp))
                DeckWindow(lid, progress, { angle.floatValue }, Modifier.zIndex(1f))
                DeckPanel(ui.current, { position.value }, ui.durationMs, lyrics, { lyrics = !lyrics }, vm::seekTo, Modifier.weight(1f))
                KeyLabels(ui.isPlaying, toggleTapes)
                Spacer(Modifier.height(103.dp))
            }
            AnimatedVisibility(tapes, enter = slideInVertically(tween(280)) { it }, exit = slideOutVertically(tween(240)) { it }) {
                TapesSection(
                    vm, lyrics, onLyrics = { lyrics = !lyrics; tapes = false },
                    Modifier.fillMaxSize().metal(LocalArt.current.plate, screen, origin).padding(top = top + 50.dp, bottom = bottom + 103.dp),
                )
            }
            DeckHeader(Modifier.padding(top = top)) { if (tapes) tapes = false else vm.leave() }
            KeyBase(Modifier.align(Alignment.BottomCenter).padding(bottom = bottom)) {
                DeckKey(R.drawable.cassette_key_rec, 37.dp, stringResource(R.string.cassette_tapes), down = tapes, onTap = toggleTapes)
                DeckKey(R.drawable.cassette_key_rew, 84.dp, stringResource(R.string.player_previous), onHold = { wind(if (it) -1 else 0) }) {
                    sounds.play(KeySound.PREVIOUS); vm.previous()
                }
                DeckKey(R.drawable.cassette_key_ff, 131.dp, stringResource(R.string.player_next), onHold = { wind(if (it) 1 else 0) }) {
                    sounds.play(KeySound.NEXT); vm.next()
                }
                DeckKey(R.drawable.cassette_key_play, 178.dp, stringResource(if (ui.isPlaying) R.string.player_pause else R.string.player_play), down = ui.isPlaying) {
                    if (ui.isPlaying) { sounds.play(KeySound.RELEASE); vm.pause() } else { sounds.play(KeySound.PLAY); lid.open = false; if (!vm.play() && !access()) notice = empty }
                }
                DeckKey(R.drawable.cassette_key_stop, 225.dp, stringResource(R.string.cassette_stop)) {
                    sounds.play(KeySound.STOP)
                    if (ui.isPlaying) vm.pause() else lid.open = !lid.open
                }
            }
            notice?.let { DeckNotice(it, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 114.dp)) }
        }
    }
}
