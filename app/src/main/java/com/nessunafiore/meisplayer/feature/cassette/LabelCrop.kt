package com.nessunafiore.meisplayer.feature.cassette

import android.graphics.Bitmap
import coil.size.Size
import coil.transform.Transformation
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/** Recorta la franja de la portada que cabe en la etiqueta, buscando dónde hay más que ver. */
class LabelCrop : Transformation {
    override val cacheKey = "labelCrop"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val small = Bitmap.createScaledBitmap(input, SIDE, SIDE, true)
        val pixels = IntArray(SIDE * SIDE).also { small.getPixels(it, 0, SIDE, 0, 0, SIDE, SIDE) }
        val band = (100 * RATIO * input.width / input.height).roundToInt().coerceIn(1, 100)
        val top = input.height * best(detail(pixels), band) / 100
        val height = (input.width * RATIO).roundToInt().coerceIn(1, input.height - top)
        return Bitmap.createBitmap(input, 0, top, input.width, height)
    }

    companion object {
        /** Alto entre ancho del hueco de la etiqueta. */
        const val RATIO = 0.4115f
        const val SIDE = 100

        /** Cuánto detalle tiene cada fila: bordes, que es donde están las caras y los títulos. */
        fun detail(pixels: IntArray): IntArray {
            val light = IntArray(pixels.size) { i -> pixels[i].let { ((it shr 16 and 0xFF) * 299 + (it shr 8 and 0xFF) * 587 + (it and 0xFF) * 114) / 1000 } }
            return IntArray(SIDE) { y ->
                if (y !in 3..SIDE - 4) return@IntArray 0
                (4 until SIDE - 4).sumOf { x ->
                    var edge = 9 * light[y * SIDE + x]
                    for (dy in -1..1) for (dx in -1..1) edge -= light[(y + dy) * SIDE + x + dx]
                    edge.coerceIn(0, 90)
                }
            }
        }

        /** Primera fila de la mejor franja de [band] filas; se prefiere un poco la parte de arriba. */
        fun best(rows: IntArray, band: Int): Int {
            val room = rows.size - band
            if (room <= 0) return 0
            val liked = room * 0.2f
            return (0..room).maxByOrNull { top ->
                val far = (abs(top - liked) / room).toDouble().pow(1.3)
                (top until top + band).sumOf { rows[it] } * (1 - 0.9 * far)
            } ?: 0
        }
    }
}
