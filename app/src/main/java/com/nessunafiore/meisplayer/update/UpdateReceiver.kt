package com.nessunafiore.meisplayer.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.IntentCompat
import com.nessunafiore.meisplayer.AppGraph
import com.nessunafiore.meisplayer.MainActivity
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.i18n.Language
import com.nessunafiore.meisplayer.data.settings.SettingsStore

/** Resultado de la instalación y aviso cuando la versión nueva ya está puesta (Android no deja reabrir la app sola). */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_MY_PACKAGE_REPLACED -> announce(context)
            RESULT -> when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_SUCCESS -> Unit
                PackageInstaller.STATUS_PENDING_USER_ACTION -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    ?.let { runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                else -> AppGraph.get(context).updater.failed()
            }
        }
    }

    private fun announce(base: Context) {
        val context = Language.wrap(base, SettingsStore(base).value.language ?: Language.ES)
        val manager = base.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.update_title), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(base, 0, Intent(base, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val note = NotificationCompat.Builder(base, CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(context.getString(R.string.update_done)).setContentText(context.getString(R.string.update_open)).setContentIntent(open).setAutoCancel(true).build()
        runCatching { manager.notify(ID, note) }
    }

    companion object {
        const val RESULT = "com.nessunafiore.meisplayer.UPDATE_RESULT"
        private const val CHANNEL = "updates"
        private const val ID = 77
    }
}
