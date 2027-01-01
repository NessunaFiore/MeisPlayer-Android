package com.nessunafiore.meisplayer.feature.mp3

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.feature.skins.SkinPlayerViewModel
import kotlinx.coroutines.delay

private const val STEP_MS = 3_000L
/** Entre dos pasos, menos que esto es girar deprisa. */
private const val FAST_MS = 110L

/** Textos que necesitan los gestos. */
class HandTexts(val add: String, val added: String, val addedMany: (Int) -> String, val remove: String, val cancel: String, val empty: String)

/** Qué hace cada gesto de la rueda según la pantalla en la que se está. */
class Hands(
    private val vm: SkinPlayerViewModel, private val nav: Mp3Nav, private val say: (String) -> Unit, private val tick: (Boolean) -> Unit, private val texts: HandTexts,
    private val askAccess: () -> Boolean,
) {
    /** Filas de la pantalla actual. */
    var rows: List<Row> = emptyList()
    var choice by mutableStateOf<Choice?>(null)
        private set
    /** Inicial que se enseña al recorrer deprisa una lista larga. */
    var initial by mutableStateOf<String?>(null)
    /** A dónde se está llevando la canción; se aplica al dejar de girar. */
    var seekingTo by mutableStateOf<Long?>(null)
    var turns by mutableIntStateOf(0)
        private set
    private var last = 0L
    private var run = 0

    fun turn(by: Int) {
        val menu = choice
        if (menu != null) {
            val to = (menu.stop.at + by).coerceIn(menu.options.indices)
            if (to != menu.stop.at) { menu.stop.at = to; tick(false) }
            return
        }
        if (nav.here.page == Page.Now) return seek(by)
        val now = SystemClock.uptimeMillis()
        run = if (now - last < FAST_MS) run + 1 else 0
        last = now
        // En listas muy largas, girar deprisa salta de varias en varias.
        val fast = if (run > 24 && rows.size > 80) 1 + rows.size / 80 else 1
        if (!nav.move(by * fast.coerceAtMost(12), rows.size)) return
        tick(false)
        if (run > 5 && nav.here.page in SPELLED) { initial = initialOf(rows[nav.here.at].text); turns++ }
    }

    private fun seek(by: Int) {
        val length = vm.ui.value.durationMs
        if (length <= 0) return
        if (nav.mode == NowMode.INFO) nav.mode = NowMode.SCRUB
        seekingTo = ((seekingTo ?: vm.position.value) + by * STEP_MS).coerceIn(0, (length - 1_000).coerceAtLeast(0))
        turns++
        tick(false)
    }

    fun press(side: Side) {
        tick(true)
        when (side) {
            Side.CENTER -> if (choice != null) choose(choice!!.stop.at) else select()
            Side.MENU -> back()
            Side.NEXT -> vm.next()
            Side.PREVIOUS -> vm.previous()
            Side.PLAY -> if (vm.ui.value.isPlaying) vm.pause() else if (!vm.play() && !askAccess()) say(texts.empty)
        }
    }

    fun back() { if (choice != null) choice = null else nav.back() }

    fun tap(index: Int) { nav.here.at = index; tick(true); select() }

    fun choose(index: Int) {
        val menu = choice ?: return
        choice = null
        menu.options[index].second()
    }

    private fun select() {
        if (nav.here.page == Page.Now) { nav.mode = NowMode.entries[(nav.mode.ordinal + 1) % NowMode.entries.size]; return }
        val row = rows.getOrNull(nav.here.at) ?: return
        if (row.opens == null) return row.run()
        val at = when (row.opens) {
            Page.Queue -> vm.ui.value.index.coerceAtLeast(0)
            Page.Colors -> row.color?.ordinal ?: 0
            else -> 0
        }
        if (row.opens == Page.Now) nav.openNow() else nav.open(row.opens, at)
    }

    /** Mantener: el centro abre las opciones, Menú va al principio y los lados rebobinan o adelantan. */
    fun hold(side: Side, on: Boolean) {
        when (side) {
            Side.NEXT, Side.PREVIOUS -> vm.wind(if (!on) 0 else if (side == Side.NEXT) 1 else -1)
            Side.MENU -> if (on) { tick(true); choice = null; nav.home() }
            Side.CENTER -> if (on) options()
            Side.PLAY -> Unit
        }
    }

    private fun options() {
        val row = rows.getOrNull(nav.here.at)?.takeIf { it.tracks.isNotEmpty() && choice == null } ?: return
        val at = nav.here.at
        tick(true)
        val act = if (nav.here.page == Page.Queue) texts.remove to { vm.remove(at); nav.here.at = at.coerceAtMost((rows.size - 2).coerceAtLeast(0)) }
        else texts.add to { vm.enqueue(row.tracks); say(if (row.tracks.size == 1) texts.added else texts.addedMany(row.tracks.size)) }
        choice = Choice(row.text, listOf(act, texts.cancel to {}))
    }

    /** Aplica lo girado y guarda la barra de avance cuando la rueda se queda quieta. */
    suspend fun rest() {
        delay(250)
        seekingTo?.let { vm.seekTo(it.toFloat() / vm.ui.value.durationMs.coerceAtLeast(1)) }
        delay(200)
        seekingTo = null
        initial = null
        delay(1_700)
        if (nav.mode == NowMode.SCRUB) nav.mode = NowMode.INFO
    }

    private companion object { val SPELLED = setOf(Page.Songs, Page.Artists, Page.Albums) }
}

@Composable
fun rememberHands(vm: SkinPlayerViewModel, mp3: Mp3ViewModel, say: (String) -> Unit, askAccess: () -> Boolean, tick: (Boolean) -> Unit): Hands {
    val many = androidx.compose.ui.platform.LocalContext.current.resources
    val texts = HandTexts(
        stringResource(R.string.menu_addToQueue), stringResource(R.string.toast_queued), { many.getString(R.string.toast_queuedCount, it) },
        stringResource(R.string.cassette_remove), stringResource(R.string.common_cancel), stringResource(R.string.cassette_empty),
    )
    val speak = androidx.compose.runtime.rememberUpdatedState(say)
    val sound = androidx.compose.runtime.rememberUpdatedState(tick)
    val ask = androidx.compose.runtime.rememberUpdatedState(askAccess)
    val hands = remember(texts.add) { Hands(vm, mp3.nav, { speak.value(it) }, { sound.value(it) }, texts) { ask.value() } }
    hands.rows = rememberRows(mp3.nav.here.page, vm, mp3, say)
    LaunchedEffect(hands.turns) { if (hands.turns > 0) hands.rest() }
    return hands
}
