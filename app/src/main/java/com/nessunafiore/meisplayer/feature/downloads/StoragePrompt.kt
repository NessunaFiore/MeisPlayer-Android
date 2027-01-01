package com.nessunafiore.meisplayer.feature.downloads

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.ui.LocalToast
import com.nessunafiore.meisplayer.download.StorageAccess

/** Pide el permiso para guardar canciones cuando una descarga lo necesita. */
@Composable
fun StoragePrompt() {
    val vm = downloadsViewModel()
    val asking by vm.needsStorage.collectAsState()
    val toast = LocalToast.current
    val denied = stringResource(R.string.downloads_storageDenied)
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answer ->
        val ok = answer.values.all { it }
        vm.storageAnswered(ok)
        if (!ok) toast(denied)
    }
    LaunchedEffect(asking) { if (asking) request.launch(StorageAccess.permissions) }
}
