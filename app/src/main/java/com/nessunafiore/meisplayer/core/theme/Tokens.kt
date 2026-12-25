package com.nessunafiore.meisplayer.core.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Tokens de forma y espacio: espejo de space.css y radius.css del escritorio. */
object Space {
    val s1 = 4.dp; val s2 = 8.dp; val s3 = 12.dp; val s4 = 16.dp
    val s5 = 20.dp; val s6 = 24.dp; val s7 = 32.dp; val s8 = 48.dp
}

object Radius {
    val sm = RoundedCornerShape(6.dp)
    val md = RoundedCornerShape(10.dp)
    val lg = RoundedCornerShape(22.dp)
    val full = RoundedCornerShape(percent = 50)
}

object Sizes {
    val row = 56.dp
    val coverSm = 44.dp
    val card = 164.dp
    val control = 36.dp
    val controlLg = 48.dp
    val miniPlayer = 64.dp
}
