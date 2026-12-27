package com.nessunafiore.meisplayer.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import com.nessunafiore.meisplayer.AppGraph

/** Resultado de la instalación y aviso cuando la versión nueva ya está puesta (Android no deja reabrir la app sola). */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_MY_PACKAGE_REPLACED -> UpdateNotice(context).installed()
            RESULT -> when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_SUCCESS -> Unit
                PackageInstaller.STATUS_PENDING_USER_ACTION -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    ?.let { runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                else -> AppGraph.get(context).updater.failed()
            }
        }
    }

    companion object {
        const val RESULT = "com.nessunafiore.meisplayer.UPDATE_RESULT"
    }
}
