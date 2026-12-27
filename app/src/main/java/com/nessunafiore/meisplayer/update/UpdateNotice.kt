package com.nessunafiore.meisplayer.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.nessunafiore.meisplayer.MainActivity
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.core.i18n.Language
import com.nessunafiore.meisplayer.data.settings.SettingsStore

/** Notificaciones de las actualizaciones, en el idioma elegido en la app. Sin permiso de notificaciones no sale nada. */
class UpdateNotice(private val base: Context) {
    private val manager = base.getSystemService(NotificationManager::class.java)

    /** Hay una versión nueva; al tocarla se abre donde está el botón Actualizar. */
    fun available(version: String) = show(AVAILABLE, android.R.drawable.stat_sys_download, ACTION_OPEN) {
        it.getString(R.string.update_available, version) to it.getString(R.string.update_tap)
    }

    /** La versión nueva ya está puesta. */
    fun installed() {
        manager.cancel(AVAILABLE)
        show(INSTALLED, android.R.drawable.stat_sys_download_done, null) { it.getString(R.string.update_done) to it.getString(R.string.update_open) }
    }

    private fun show(id: Int, icon: Int, action: String?, words: (Context) -> Pair<String, String>) {
        val context = Language.wrap(base, SettingsStore(base).value.language ?: Language.ES)
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.update_title), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(base, 0, Intent(base, MainActivity::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE)
        val (title, text) = words(context)
        val note = NotificationCompat.Builder(base, CHANNEL).setSmallIcon(icon).setContentTitle(title).setContentText(text).setContentIntent(open).setAutoCancel(true).build()
        runCatching { manager.notify(id, note) }
    }

    companion object {
        /** Pide a la app que abra la pantalla con el botón Actualizar. */
        const val ACTION_OPEN = "com.nessunafiore.meisplayer.OPEN_UPDATE"
        private const val CHANNEL = "updates"
        private const val INSTALLED = 77
        private const val AVAILABLE = 78
    }
}
