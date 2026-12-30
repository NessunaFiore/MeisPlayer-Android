package com.nessunafiore.meisplayer.wrapped

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.nessunafiore.meisplayer.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** Genera la tarjeta 9:16 limpia del Wrapped y abre la hoja nativa de compartir de Android. */
object WrappedShare {
    suspend fun share(context: Context, summary: WrappedSummary) {
        val file = withContext(Dispatchers.IO) { renderPng(context, summary) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.wrapped_share)))
    }

    private fun renderPng(context: Context, s: WrappedSummary): File {
        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.parseColor("#3B0764"), Color.parseColor("#180C1F"), Color.parseColor("#701A75")),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)

        val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(145, 14, 10, 20) }
        c.drawRoundRect(RectF(72f, 180f, w - 72f, h - 180f), 64f, 64f, card)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(95, 244, 114, 182)
        }
        c.drawRoundRect(RectF(72f, 180f, w - 72f, h - 180f), 64f, 64f, border)

        val kicker = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F9A8D4")
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val label = WrappedNotice.periodLabel(context, s.period)
        c.drawText("MEISPLAYER WRAPPED ${label.uppercase()}", 132f, 300f, kicker)

        val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 96f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val topArtist = s.topArtists.firstOrNull()?.name ?: "MeisPlayer"
        c.drawText(ellipsize(topArtist, 18), 132f, 420f, big)

        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(205, 255, 255, 255)
            textSize = 44f
        }
        c.drawText("${s.totalMinutes} min · ${s.totalPlays} rep.", 132f, 495f, sub)

        val section = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F472B6")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val row = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
        }

        var y = 630f
        c.drawText(context.getString(R.string.wrapped_topArtists).uppercase(), 132f, y, section)
        y += 66f
        s.topArtists.take(5).forEachIndexed { i, a ->
            c.drawText("${i + 1}. ${ellipsize(a.name, 26)}", 132f, y, row)
            y += 68f
        }

        y += 54f
        c.drawText(context.getString(R.string.wrapped_topSongs).uppercase(), 132f, y, section)
        y += 66f
        s.topSongs.take(5).forEachIndexed { i, song ->
            c.drawText("${i + 1}. ${ellipsize(song.track.title, 26)}", 132f, y, row)
            y += 68f
        }

        val foot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 255, 255, 255)
            textSize = 36f
            textAlign = Paint.Align.CENTER
        }
        c.drawText("meisplayer.pages.dev", w / 2f, h - 245f, foot)

        val dir = File(context.cacheDir, "wrapped").apply { mkdirs() }
        val out = File(dir, "wrapped_${s.year}.png")
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bmp.recycle()
        return out
    }

    private fun ellipsize(text: String, max: Int): String =
        if (text.length <= max) text else text.take(max - 1).trimEnd() + "…"
}
