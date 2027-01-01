package com.nessunafiore.meisplayer.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.nessunafiore.meisplayer.AppGraph
import com.nessunafiore.meisplayer.R
import com.nessunafiore.meisplayer.data.db.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Mantiene vivo el proceso mientras hay descargas y muestra su progreso. Se detiene sola al terminar. */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var watching: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.menu_download), NotificationManager.IMPORTANCE_LOW))
        }
        startFg(build(0, 0))
        val manager = AppGraph.get(this).downloads
        // Puede pedirse otra vez en marcha: solo vigila la última, y así no se cierra con trabajo recién llegado.
        watching?.cancel()
        watching = scope.launch {
            manager.rows.collect { rows ->
                val total = rows.count { it.status != DownloadStatus.FAILED && it.status != DownloadStatus.SKIPPED }
                val done = rows.count { it.status == DownloadStatus.DONE }
                if (!manager.hasWork()) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(startId); return@collect }
                nm.notify(ID, build(done, total))
            }
        }
        return START_NOT_STICKY
    }

    private fun startFg(n: Notification) {
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(ID, n)
    }

    private fun build(done: Int, total: Int): Notification =
        NotificationCompat.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(getString(R.string.downloads_notif)).setContentText(getString(R.string.downloads_count, done, total))
            .setProgress(total, done, total == 0).setOngoing(true).setOnlyAlertOnce(true).build()

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    private companion object { const val CHANNEL = "downloads"; const val ID = 42 }
}
