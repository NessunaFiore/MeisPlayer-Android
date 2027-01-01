package com.nessunafiore.meisplayer.feature.skins

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.nessunafiore.meisplayer.feature.library.audioPermission

/** Lee la música del teléfono al entrar y pide permiso si falta. Lo que devuelve vuelve a pedirlo; falso si ya se tiene. */
@Composable
fun rememberMusicAccess(onGranted: () -> Unit): () -> Boolean {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, audioPermission()) == PackageManager.PERMISSION_GRANTED) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(granted) { if (granted) onGranted() else request.launch(audioPermission()) }
    return { if (granted) false else { request.launch(audioPermission()); true } }
}
