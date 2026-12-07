package com.example.meisplayerandroid

import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import com.example.meisplayerandroid.ui.AppPrincipal
import com.example.meisplayerandroid.ui.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(this))
        }

        configurarIconoTarea()
        createNotificationChannel()

        setContent {
            val esOscuro = when (viewModel.modoTema) {
                "oscuro" -> true
                "claro" -> false
                else -> isSystemInDarkTheme()
            }
            val esquematicoColores = if (esOscuro) darkColorScheme() else lightColorScheme()

            MaterialTheme(colorScheme = esquematicoColores) {
                AppPrincipal(viewModel)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun configurarIconoTarea() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val td = ActivityManager.TaskDescription.Builder()
                    .setLabel(getString(R.string.app_name))
                    .setIcon(R.mipmap.ic_launcher)
                    .build()
                setTaskDescription(td)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val td = ActivityManager.TaskDescription(getString(R.string.app_name), R.mipmap.ic_launcher)
                setTaskDescription(td)
            } else {
                val bm = BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
                val td = ActivityManager.TaskDescription(getString(R.string.app_name), bm)
                setTaskDescription(td)
            }
        } catch (e: Exception) {
            // Ignorar en caso de incompatibilidad con emulador
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Descargas"
            val descriptionText = "Notificaciones de descarga"
            val importance = NotificationManager.IMPORTANCE_LOW
            val channel = NotificationChannel("descargas_channel", name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}
