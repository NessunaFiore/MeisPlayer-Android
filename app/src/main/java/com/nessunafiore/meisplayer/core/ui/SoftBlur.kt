package com.nessunafiore.meisplayer.core.ui

import android.graphics.Bitmap
import coil.size.Size
import coil.transform.Transformation

/** Difumina una copia diminuta de la imagen, una sola vez; al ampliarla se ve suave sin trabajo para la gráfica. Sirve en cualquier Android. */
class SoftBlur : Transformation {
    override val cacheKey = "softBlur-$SIDE-$RADIUS"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val small = Bitmap.createScaledBitmap(input, SIDE, (SIDE * input.height / input.width).coerceAtLeast(1), true)
        val pixels = IntArray(small.width * small.height)
        small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
        return Bitmap.createBitmap(blur(pixels, small.width, small.height, RADIUS), small.width, small.height, Bitmap.Config.ARGB_8888)
    }

    companion object {
        const val SIDE = 64
        private const val RADIUS = 3
        private const val PASSES = 3

        /** Tres medias seguidas se parecen a un desenfoque gaussiano. */
        fun blur(pixels: IntArray, width: Int, height: Int, radius: Int): IntArray {
            var out = pixels
            repeat(PASSES) {
                out = average(out, width, height, radius, 1, 0)
                out = average(out, width, height, radius, 0, 1)
            }
            return out
        }

        private fun average(from: IntArray, width: Int, height: Int, radius: Int, dx: Int, dy: Int) = IntArray(from.size) { i ->
            var r = 0; var g = 0; var b = 0
            for (k in -radius..radius) {
                val x = (i % width + k * dx).coerceIn(0, width - 1)
                val y = (i / width + k * dy).coerceIn(0, height - 1)
                val c = from[y * width + x]
                r += c shr 16 and 0xFF; g += c shr 8 and 0xFF; b += c and 0xFF
            }
            val n = 2 * radius + 1
            (0xFF shl 24) or (r / n shl 16) or (g / n shl 8) or (b / n)
        }
    }
}
