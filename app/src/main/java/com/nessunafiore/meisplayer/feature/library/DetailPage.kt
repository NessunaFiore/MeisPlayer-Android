package com.nessunafiore.meisplayer.feature.library

import androidx.compose.foundation.layout.WindowInsets
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.LibraryAddCheck
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.CoverArt
import com.nessunafiore.meisplayer.core.ui.EmptyState
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.PlayButton
import com.nessunafiore.meisplayer.core.ui.SearchField
import com.nessunafiore.meisplayer.core.ui.TrackRowSkeleton
import com.nessunafiore.meisplayer.core.ui.skeleton
import com.nessunafiore.meisplayer.core.util.formatLength
import com.nessunafiore.meisplayer.data.library.filterQuery
import com.nessunafiore.meisplayer.feature.pins.PinButton
import com.nessunafiore.meisplayer.feature.pins.pinOf
import com.nessunafiore.meisplayer.feature.player.TrackList
import com.nessunafiore.meisplayer.feature.player.playerViewModel
import com.nessunafiore.meisplayer.feature.shell.NavState
import com.nessunafiore.meisplayer.model.Track

private val BarHeight = 56.dp
private val MinCover = 260.dp
private const val LOADING_ROWS = 6

/** Lo que suena viene de esta lista: está en ella y toda ella está en la cola. */
fun playsFrom(current: Track?, queue: List<Track>, tracks: List<Track>): Boolean {
    if (current == null || tracks.isEmpty() || queue.size < tracks.size) return false
    if (tracks.none { it.id == current.id }) return false
    val queued = queue.mapTo(HashSet()) { it.id }
    return tracks.all { it.id in queued }
}

/**
 * Página de un álbum, una playlist o una carpeta, esté donde esté: portada a todo el ancho con sus datos, acciones y canciones.
 * Lleva su propio encabezado. [tracks]: null mientras se cargan. [empty]: qué decir si no hay ninguna.
 */
@Composable
fun DetailPage(
    source: ListSource, title: String, creator: String, cover: String?, tracks: List<Track>?, nav: NavState,
    icon: ImageVector = Icons.Rounded.MusicNote, inLibrary: Boolean = false, empty: @Composable () -> Unit,
) {
    val actions = listActions()
    val options = listOptions(source, tracks, inLibrary)
    val all = tracks.orEmpty()
    val playlistId = (source as? ListSource.Saved)?.id
    // Mientras carga se usa otra posición: con la lista corta se perdería la guardada.
    val list = rememberLazyListState()
    val waiting = rememberLazyListState()
    val state = if (tracks == null) waiting else list
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<ListDialog?>(null) }
    val searching = query
    val back: () -> Unit = { if (query != null) query = null else nav.pop() }
    BackHandler(searching != null, back)

    if (searching != null) {
        val found = remember(all, searching) { all.filterQuery(searching) }
        Column(Modifier.fillMaxSize().background(Meis.palette.bg)) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Space.s2, vertical = Space.s1),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2),
            ) {
                IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.common_back), back, size = 44.dp)
                SearchField(searching, { query = it }, title, Modifier.weight(1f))
            }
            if (found.isEmpty()) EmptyState(stringResource(R.string.search_noResults))
            else key(searching) { TrackList(found, Modifier.weight(1f), playlistId = playlistId, queue = all) }
        }
        return
    }

    val screen = LocalConfiguration.current
    // Cuadrada en vertical; en horizontal o en tabletas, sin comerse la pantalla.
    val height = minOf(screen.screenWidthDp.dp, (screen.screenHeightDp * 0.5f).dp).coerceAtLeast(MinCover)
    val density = LocalDensity.current
    val limit = with(density) { (height - BarHeight).roundToPx() } - WindowInsets.statusBars.getTop(density)
    val gone by remember(state, limit) { derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset >= limit } }
    // Sobre la portada, los iconos del sistema van en claro.
    DisposableEffect(gone) {
        val token = Any()
        if (!gone) nav.overCover = token
        onDispose { if (nav.overCover === token) nav.overCover = null }
    }

    Box(Modifier.fillMaxSize()) {
        key(tracks == null) {
            TrackList(all, Modifier.fillMaxSize(), playlistId = playlistId, state = state, header = {
                item(contentType = "cover") { DetailCover(title, creator, lengthOf(all), cover, icon, height) }
                if (all.isNotEmpty()) item(contentType = "controls") {
                    Controls(source, all, options, actions) { dialog = it }
                }
            }, footer = {
                if (tracks == null) item { Column(Modifier.padding(top = Space.s4).skeleton()) { repeat(LOADING_ROWS) { TrackRowSkeleton(it) } } }
                else if (tracks.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(vertical = Space.s6), Alignment.Center) { empty() } }
            })
        }
        DetailBar(title, gone, back) { menu = true }
    }
    if (menu) ListMenu(source, inLibrary, all, onSearch = { menu = false; query = "" }, onRemoved = { nav.pop() }) { menu = false }
    ListDialogs(dialog, source, options.saved, { nav.pop() }) { dialog = null }
}

/** Duración de la lista; null si no se sabe la de ninguna canción. */
private fun lengthOf(tracks: List<Track>): String? {
    val total = tracks.sumOf { it.durationMs }
    return if (total <= 0) null else formatLength(total, partial = tracks.any { it.durationMs <= 0 })
}

@Composable
private fun DetailCover(title: String, creator: String, length: String?, cover: String?, icon: ImageVector, height: Dp) {
    val p = Meis.palette
    // En los temas oscuros se funde con el fondo; en los claros queda una sombra para leer el texto en blanco.
    val dark = p.bg.luminance() < 0.12f
    val shade = if (dark) p.bg else Color.Black
    Box(Modifier.fillMaxWidth().height(height)) {
        CoverArt(remember(cover) { largeCover(cover) }, 96.dp, Modifier.fillMaxSize(), icon)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 0.7f to shade.copy(alpha = 0.62f), 1f to shade.copy(alpha = if (dark) 1f else 0.82f))))
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = Space.s5, vertical = Space.s4),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s1),
        ) {
            Text(
                title, Modifier.semantics { heading() }, color = Color.White, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (creator.isNotBlank()) Text(creator, color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (length != null) Text(length, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Las miniaturas de YouTube Music se ven borrosas a todo el ancho: se pide la misma imagen más grande. */
internal fun largeCover(url: String?): String? = url?.replace(Regex("=w\\d+-h\\d+$"), "=w1080-h1080")

/** Acciones secundarias a la izquierda y, a la derecha, el botón grande de reproducir o pausar. */
@Composable
private fun Controls(source: ListSource, tracks: List<Track>, options: ListOptions, actions: ListActions, ask: (ListDialog) -> Unit) {
    val p = Meis.palette
    val player = playerViewModel()
    val ui by player.ui.collectAsState()
    val here = remember(ui.current?.id, ui.queue, tracks) { playsFrom(ui.current, ui.queue, tracks) }
    val playing = here && ui.isPlaying
    Row(Modifier.fillMaxWidth().padding(start = Space.s2, end = Space.s4, top = Space.s2, bottom = Space.s2), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Icons.Rounded.Shuffle, stringResource(R.string.library_shuffleEverything), { actions.shuffle(source, tracks) }, size = 44.dp)
        options.kept?.let { kept ->
            IconBtn(
                if (kept) Icons.Rounded.LibraryAddCheck else Icons.Rounded.LibraryAdd, stringResource(if (kept) R.string.menu_removeFromLibrary else R.string.detail_keep),
                { toggleKept(source, options, tracks, actions, ask) }, tint = if (kept) p.accent else p.text, size = 44.dp,
            )
        }
        if (options.downloadable) IconBtn(Icons.Rounded.Download, stringResource(R.string.menu_download), { actions.download(source, tracks) }, size = 44.dp)
        IconBtn(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.menu_addToQueue), { actions.enqueue(source, tracks) }, size = 44.dp)
        PinButton(pinOf(source, options.saved))
        Spacer(Modifier.weight(1f))
        PlayButton(
            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (playing) R.string.player_pause else R.string.player_play),
            { if (here) player.toggle() else actions.play(source, tracks) }, size = 60.dp,
        )
    }
}

/** Volver y más opciones: sobre la portada, en círculos oscuros; cuando ya no se ve, en una barra lisa con el nombre. */
@Composable
private fun DetailBar(title: String, solid: Boolean, onBack: () -> Unit, onMore: () -> Unit) {
    val p = Meis.palette
    val fill by animateColorAsState(if (solid) p.bg else p.bg.copy(alpha = 0f), tween(140), label = "bar")
    val button = if (solid) Modifier else Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape)
    val tint = if (solid) p.text else Color.White
    Row(
        // Con la barra a la vista, un toque en ella no llega a la canción de debajo.
        Modifier.fillMaxWidth().drawBehind { drawRect(fill) }.then(if (solid) Modifier.pointerInput(Unit) { detectTapGestures { } } else Modifier)
            .statusBarsPadding().heightIn(min = BarHeight).padding(horizontal = Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.common_back), onBack, button, tint = tint, size = 44.dp)
        if (solid) Text(title, Modifier.weight(1f).padding(horizontal = Space.s2), color = p.text, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        else Spacer(Modifier.weight(1f))
        IconBtn(Icons.Rounded.MoreVert, stringResource(R.string.player_more), onMore, button, tint = tint, size = 44.dp)
    }
}
