package com.nessunafiore.meisplayer.wrapped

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

/** Notificación local única cuando el Wrapped anual está listo. */
class WrappedNotice(private val base: Context) {
    private val manager = base.getSystemService(NotificationManager::class.java)

    fun notifyReady(period: WrappedPeriod, topArtist: String, otherArtists: Int) {
        val context = Language.wrap(base, SettingsStore(base).value.language ?: Language.ES)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.wrapped_channel), NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        val label = periodLabel(context, period)
        val intent = Intent(base, MainActivity::class.java).setAction(ACTION_OPEN).putExtra(EXTRA_YEAR, period.year)
        val open = PendingIntent.getActivity(base, period.key.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val title = context.getString(R.string.wrapped_notifTitle, label)
        val body = if (topArtist.isNotBlank() && otherArtists > 0) {
            context.getString(R.string.wrapped_notifBody, topArtist, otherArtists.toString())
        } else {
            context.getString(R.string.wrapped_notifBodySimple, label)
        }
        val note = NotificationCompat.Builder(base, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(NOTIF_ID, note) }
    }

    companion object {
        const val ACTION_OPEN = "com.nessunafiore.meisplayer.OPEN_WRAPPED"
        const val EXTRA_YEAR = "wrapped_year"
        private const val CHANNEL = "wrapped"
        private const val NOTIF_ID = 88

        fun periodLabel(context: Context, period: WrappedPeriod): String = when (period.quarter) {
            1 -> context.getString(R.string.wrapped_q1, period.year.toString())
            2 -> context.getString(R.string.wrapped_q2, period.year.toString())
            3 -> context.getString(R.string.wrapped_q3, period.year.toString())
            else -> period.year.toString()
        }
    }
}
