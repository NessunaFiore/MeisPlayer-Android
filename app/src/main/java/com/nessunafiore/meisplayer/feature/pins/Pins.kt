package com.nessunafiore.meisplayer.feature.pins

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.ui.IconBtn
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.core.ui.SheetAction
import com.nessunafiore.meisplayer.core.ui.graphViewModel
import com.nessunafiore.meisplayer.data.pins.Pin
import com.nessunafiore.meisplayer.data.pins.PinKind
import com.nessunafiore.meisplayer.data.pins.PinStore
import com.nessunafiore.meisplayer.feature.library.GroupKind
import com.nessunafiore.meisplayer.feature.library.ListSource
import com.nessunafiore.meisplayer.model.Playlist

class PinsViewModel(private val store: PinStore) : ViewModel() {
    val items = store.items
    fun toggle(pin: Pin) = store.toggle(pin)
}

@Composable
fun pinsViewModel() = graphViewModel { PinsViewModel(pins) }

/** Cómo se fija una lista; null si no se puede. [saved]: su copia en la biblioteca: un álbum es el mismo se abra desde donde se abra. */
fun pinOf(source: ListSource, saved: Playlist? = null): Pin? = when (source) {
    is ListSource.Saved -> {
        val album = saved?.takeIf { it.isAlbum }
        if (album != null) Pin(PinKind.ALBUM, Pin.YOUTUBE + album.source, album.name, album.artist, album.cover)
        else Pin(PinKind.PLAYLIST, Pin.LIST + source.id, source.title, cover = saved?.cover)
    }
    is ListSource.Remote -> Pin(
        if (source.isAlbum) PinKind.ALBUM else if (source.isArtist) PinKind.ARTIST else PinKind.PLAYLIST,
        Pin.YOUTUBE + source.browseId, source.title, source.detail, source.cover,
    )
    is ListSource.Grouped -> when (source.kind) {
        GroupKind.ALBUM -> Pin(PinKind.ALBUM, Pin.GROUP + source.group.key, source.title, source.group.subtitle, source.group.cover)
        GroupKind.ARTIST -> Pin(PinKind.ARTIST, Pin.GROUP + source.group.key, source.title, cover = source.group.cover)
        GroupKind.FOLDER -> null
    }
    // Local y YouTube ya están siempre arriba.
    is ListSource.Auto -> null
}

/** Opción de menú para fijar o dejar de fijar. */
@Composable
fun pinAction(pin: Pin?): SheetAction? {
    val vm = pinsViewModel()
    val items by vm.items.collectAsState()
    val toast = LocalToast.current
    val done = stringResource(R.string.toast_pinned); val undone = stringResource(R.string.toast_unpinned)
    if (pin == null) return null
    val on = items.any { it.same(pin) }
    return SheetAction(if (on) Icons.Rounded.PushPin else Icons.Outlined.PushPin, stringResource(if (on) R.string.menu_unpin else R.string.menu_pin)) {
        toast(if (vm.toggle(pin)) done else undone)
    }
}

/** El mismo gesto como botón, en la página de un álbum, artista o playlist. */
@Composable
fun PinButton(pin: Pin?) {
    val action = pinAction(pin) ?: return
    val on = action.icon == Icons.Rounded.PushPin
    IconBtn(action.icon, action.label, action.onClick, tint = if (on) Meis.palette.accent else Meis.palette.text, size = 44.dp)
}
