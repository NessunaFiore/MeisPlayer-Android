package com.nessunafiore.meisplayer.feature.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Radius
import com.nessunafiore.meisplayer.core.theme.ThemePalette
import com.nessunafiore.meisplayer.core.ui.rememberCoverTint
import com.nessunafiore.meisplayer.streaming.Card

/** Qué es una tarjeta; cada tipo se reconoce por su forma. */
enum class CardKind {
    SONG, ALBUM, PLAYLIST, ARTIST;

    companion object {
        /** Según cómo empieza su identificador de YouTube Music; nulo si es otra cosa, como un pódcast. */
        fun of(card: Card): CardKind? {
            val id = card.browseId.orEmpty()
            return when {
                card.track != null -> SONG
                id.startsWith("MPRE") -> ALBUM
                id.startsWith("UC") -> ARTIST
                id.startsWith("VL") -> PLAYLIST
                else -> null
            }
        }
    }
}

/** Surcos de un vinilo. */
private fun grooves(p: ThemePalette, disc: Color) =
    Brush.radialGradient(*Array(GROOVES) { i -> i / (GROOVES - 1f) to if (i % 2 == 0) disc else lerp(disc, p.textMuted, 0.45f) })

private const val GROOVES = 31

/** Lo que asoma tras la portada: un disco del color de la portada en los álbumes, más portadas en las listas. */
@Composable
internal fun BoxScope.Behind(kind: CardKind?, size: Dp, cover: String?) {
    val p = Meis.palette
    when (kind) {
        CardKind.ALBUM -> {
            val disc = rememberCoverTint(cover) ?: p.selected
            val brush = remember(disc, p) { grooves(p, disc) }
            Box(Modifier.align(Alignment.CenterEnd).offset(x = 10.dp).size(size * 0.88f).background(brush, Radius.full).border(1.dp, p.textMuted, Radius.full))
        }
        CardKind.PLAYLIST -> {
            Box(Modifier.align(Alignment.TopCenter).offset(y = (-6).dp).width(size - 32.dp).height(size / 2).background(lerp(p.surfaceRaised, p.accent, 0.3f), Radius.md))
            Box(Modifier.align(Alignment.TopCenter).offset(y = (-3).dp).width(size - 16.dp).height(size / 2).background(lerp(p.surfaceRaised, p.accent, 0.6f), Radius.md))
        }
        else -> Unit
    }
}
