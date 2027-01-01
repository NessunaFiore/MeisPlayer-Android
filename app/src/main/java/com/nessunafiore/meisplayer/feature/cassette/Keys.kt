package com.nessunafiore.meisplayer.feature.cassette

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nessunafiore.meisplayer.R

/** Sonido de cada tecla: «CassettePlayer.wav» de Garysguff, freesound.org/s/621905, CC0. */
enum class KeySound(@RawRes val file: Int) {
    TAPES(R.raw.cassette_tapes), PREVIOUS(R.raw.cassette_previous), NEXT(R.raw.cassette_next),
    PLAY(R.raw.cassette_play), RELEASE(R.raw.cassette_release), STOP(R.raw.cassette_stop),
}

class KeySounds(context: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val ids = KeySound.entries.associateWith { pool.load(context, it.file, 1) }

    fun play(sound: KeySound) { pool.play(ids.getValue(sound), VOLUME, VOLUME, 1, 0, 1f) }
    fun release() = pool.release()

    private companion object { const val VOLUME = 0.7f }
}

@Composable
fun rememberKeySounds(): KeySounds {
    val context = LocalContext.current
    val sounds = remember { KeySounds(context.applicationContext) }
    DisposableEffect(sounds) { onDispose { sounds.release() } }
    return sounds
}

private const val HOLD_MS = 420L

/** Una tecla de la grabadora. [down]: se queda hundida. [onHold] avisa al empezar y al soltar una pulsación larga. */
@Composable
fun DeckKey(@DrawableRes image: Int, x: Dp, label: String, down: Boolean = false, onHold: ((Boolean) -> Unit)? = null, onTap: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val depth by animateFloatAsState(if (pressed || down) 1f else 0f, tween(90), label = "tecla")
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    Image(
        painterResource(image), null, contentScale = ContentScale.FillBounds,
        modifier = Modifier.offset(x, 19.dp).size(47.dp, 94.dp)
            .semantics { role = Role.Button; contentDescription = label; onClick { tap(); true } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    pressed = true
                    var holding = false
                    try {
                        val up = try {
                            if (hold == null) waitForUpOrCancellation() else withTimeout(HOLD_MS) { waitForUpOrCancellation() }
                        } catch (_: PointerEventTimeoutCancellationException) {
                            holding = true
                            hold?.invoke(true)
                            waitForUpOrCancellation()
                        }
                        if (up != null && !holding) tap()
                    } finally {
                        pressed = false
                        if (holding) hold?.invoke(false)
                    }
                }
            }
            .graphicsLayer { translationY = 7.dp.toPx() * depth }.clip(RoundedCornerShape(2.dp))
            .drawWithContent { drawContent(); drawRect(Color.Black.copy(alpha = 0.28f * depth)) },
    )
}

/** Base de las teclas, con el hueco del mismo plástico. */
@Composable
fun KeyBase(modifier: Modifier = Modifier, keys: @Composable () -> Unit) {
    Box(modifier.size(360.dp, 103.dp).clipToBounds()) {
        Image(painterResource(R.drawable.cassette_keys), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        keys()
    }
}
