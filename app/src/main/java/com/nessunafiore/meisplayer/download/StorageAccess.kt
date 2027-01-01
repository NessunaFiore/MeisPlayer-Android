package com.nessunafiore.meisplayer.download

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/** Hasta Android 9, guardar en Música necesita un permiso; desde Android 10 no hace falta. */
object StorageAccess {
    val permissions = arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE)

    fun needed(sdk: Int = Build.VERSION.SDK_INT) = sdk <= Build.VERSION_CODES.P

    fun granted(context: Context) =
        !needed() || ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
}
