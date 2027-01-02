package com.nessunafiore.meisplayer.feature.library

import androidx.compose.foundation.layout.Row
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.theme.Meis
import com.nessunafiore.meisplayer.core.theme.Space
import com.nessunafiore.meisplayer.core.ui.PillButton
import com.nessunafiore.meisplayer.core.ui.activity

fun audioPermission() =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

private fun Context.canReadAudio() = ContextCompat.checkSelfPermission(this, audioPermission()) == PackageManager.PERMISSION_GRANTED

class AudioAccess(val granted: Boolean, val request: () -> Unit)

/** Si Android contesta que no tan rápido, es que ya ni pregunta. */
private const val SILENT_MS = 400L

/**
 * Permiso para leer la música del teléfono; [onGranted] se llama al entrar si ya se tiene y en cuanto se concede, también
 * desde los ajustes de Android. Si Android ya no pregunta, [AudioAccess.request] abre esos ajustes.
 */
@Composable
fun rememberAudioAccess(onGranted: () -> Unit): AudioAccess {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(context.canReadAudio()) }
    var askedAt by remember { mutableStateOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        val silent = SystemClock.elapsedRealtime() - askedAt < SILENT_MS
        if (!ok && silent && !ActivityCompat.shouldShowRequestPermissionRationale(context.activity(), audioPermission())) runCatching {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        }
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) granted = context.canReadAudio() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(granted) { if (granted) onGranted() }
    return AudioAccess(granted) { askedAt = SystemClock.elapsedRealtime(); launcher.launch(audioPermission()) }
}

/** Explica para qué es el permiso y lo pide; quien la usa la centra en su espacio. */
@Composable
fun AudioPermissionPanel(onRequest: () -> Unit, modifier: Modifier = Modifier) {
    val p = Meis.palette
    Column(modifier.fillMaxWidth().padding(Space.s6), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        Icon(Icons.Rounded.LibraryMusic, null, tint = p.accent, modifier = Modifier.size(40.dp))
        Text(stringResource(R.string.perm_title), style = MaterialTheme.typography.titleLarge, color = p.text, textAlign = TextAlign.Center)
        Text(stringResource(R.string.perm_text), color = p.textMuted, textAlign = TextAlign.Center)
        PillButton(stringResource(R.string.perm_grant), onRequest, primary = true)
    }
}

/** El mismo aviso en una línea, para cuando ya hay otras cosas que ver. */
@Composable
fun AudioPermissionRow(onRequest: () -> Unit) {
    val p = Meis.palette
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
        Icon(Icons.Rounded.LibraryMusic, null, tint = p.accent, modifier = Modifier.size(24.dp))
        Text(stringResource(R.string.perm_title), Modifier.weight(1f), color = p.text, style = MaterialTheme.typography.titleMedium)
        PillButton(stringResource(R.string.perm_grant), onRequest)
    }
}
