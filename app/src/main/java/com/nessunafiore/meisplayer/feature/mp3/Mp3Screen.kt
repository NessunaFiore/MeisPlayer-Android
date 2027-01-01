package com.nessunafiore.meisplayer.feature.mp3

import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.feature.skins.ScreenBars
import com.nessunafiore.meisplayer.feature.skins.SkinPlayerViewModel
import com.nessunafiore.meisplayer.feature.skins.rememberMusicAccess
import com.nessunafiore.meisplayer.feature.skins.skinPlayerViewModel
import kotlinx.coroutines.delay
import kotlin.math.min

/** Se dibuja siempre de este ancho y se agranda entero hasta llenar el teléfono. */
private const val WIDTH = 352f
private const val SHORTEST = 600f

/** Tema MP3: un reproductor de bolsillo con rueda, para la música del teléfono. */
@Composable
fun Mp3Screen() {
    val vm = skinPlayerViewModel()
    val mp3 = mp3ViewModel()
    LaunchedEffect(Unit) { vm.guard() }
    val settings by mp3.settings.collectAsState()
    // Al recorrer los colores, el cuerpo ya se ve con el de la fila.
    val here = mp3.nav.here
    val color = if (here.page == Page.Colors) Mp3Color.entries[here.at] else Mp3Color.fromKey(settings.mp3Color)
    ScreenBars(darkTop = !color.dark, darkBottom = !color.dark)
    val grain = ImageBitmap.imageResource(R.drawable.mp3_grain)
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val outside = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().aluminium(color, grain)) {
        val top = insets.getTop(outside).toFloat()
        val bottom = insets.getBottom(outside).toFloat()
        val density = min(constraints.maxWidth / WIDTH, (constraints.maxHeight - top - bottom) / SHORTEST)
        CompositionLocalProvider(LocalDensity provides Density(density, outside.fontScale.coerceIn(0.9f, 1.1f))) {
            Device(vm, mp3, color, Modifier.align(Alignment.TopCenter).padding(top = (top / density).dp, bottom = (bottom / density).dp).width(WIDTH.dp).fillMaxHeight())
        }
    }
}

@Composable
private fun Device(vm: SkinPlayerViewModel, mp3: Mp3ViewModel, color: Mp3Color, modifier: Modifier) {
    val ui by vm.ui.collectAsState()
    val position = vm.position.collectAsState()
    val settings by mp3.settings.collectAsState()
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notice) { if (notice != null) { delay(1_700); notice = null } }
    val say: (String) -> Unit = { notice = it }
    val tick = rememberTick()
    val access = rememberMusicAccess(vm::rescan)
    val hands = rememberHands(vm, mp3, say, access) { strong -> if (settings.mp3Click) tick.play(strong) }
    val nav = mp3.nav
    BackHandler(nav.deep || hands.choice != null) { hands.back() }
    Box(modifier) {
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 14.dp).size(320.dp, 256.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF050607))
                .border(1.dp, Brush.verticalGradient(listOf(Color(0x99000000), Color(0xBBFFFFFF))), RoundedCornerShape(13.dp)),
        ) {
            Box(Modifier.align(Alignment.Center).size(302.dp, 240.dp).clip(RoundedCornerShape(3.dp))) {
                Mp3Pages(vm, mp3, ui, { hands.seekingTo ?: position.value }, rememberBattery(), say, hands::tap)
                hands.initial?.let { BigLetter(it, Modifier.align(Alignment.Center)) }
                hands.choice?.let { ChoiceBox(it, hands::choose) }
                notice?.let {
                    Text(
                        it, Modifier.align(Alignment.BottomCenter).padding(14.dp).fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(Color(0xDD000000)).padding(8.dp),
                        style = Lcd.text, color = Color.White, textAlign = TextAlign.Center,
                    )
                }
            }
            // Reflejo del cristal.
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(
                    Brush.linearGradient(0f to Color(0x38FFFFFF), 0.33f to Color(0x12FFFFFF), 0.335f to Color(0x00FFFFFF), 1f to Color(0x00FFFFFF), start = Offset.Zero, end = Offset(size.width, size.width * 0.49f)),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                )
            }
        }
        // La rueda queda centrada en lo que sobra debajo de la pantalla.
        Box(Modifier.padding(top = 270.dp).fillMaxSize(), contentAlignment = Alignment.Center) { Wheel(color, hands::turn, hands::press, hands::hold) }
    }
}

@Composable
private fun BigLetter(text: String, modifier: Modifier) =
    Box(modifier.padding(top = 20.dp).size(74.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xAA000000)), contentAlignment = Alignment.Center) {
        Text(text, style = Lcd.text, color = Color.White, fontSize = 44.sp, lineHeight = 50.sp)
    }

/** Batería real del teléfono. */
@Composable
private fun rememberBattery(): Int {
    val context = LocalContext.current
    return produceState(100) {
        val manager = context.getSystemService(BatteryManager::class.java)
        while (true) {
            value = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
            delay(60_000)
        }
    }.value
}
