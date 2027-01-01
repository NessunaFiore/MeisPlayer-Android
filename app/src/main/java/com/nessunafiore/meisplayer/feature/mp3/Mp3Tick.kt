package com.nessunafiore.meisplayer.feature.mp3

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.nessunafiore.meisplayer.R

/** Clic corto de la rueda, generado para la app. */
class Mp3Tick(context: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val id = pool.load(context, R.raw.mp3_tick, 1)

    fun play(strong: Boolean) { pool.play(id, if (strong) 0.28f else 0.16f, if (strong) 0.28f else 0.16f, 1, 0, 1f) }
    fun release() = pool.release()
}

@Composable
fun rememberTick(): Mp3Tick {
    val context = LocalContext.current
    val tick = remember { Mp3Tick(context.applicationContext) }
    DisposableEffect(tick) { onDispose { tick.release() } }
    return tick
}
