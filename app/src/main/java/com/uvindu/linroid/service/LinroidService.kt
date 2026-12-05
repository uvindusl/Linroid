package com.uvindu.linroid.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.uvindu.linroid.LinroidApp
import com.uvindu.linroid.MainActivity
import com.uvindu.linroid.R
import com.uvindu.linroid.network.ConnectionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Keeps KDE Connect discovery, TCP server, and active TLS links alive
 * in the background even when MainActivity is minimized or closed.
 */
class LinroidService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.Main.immediate + Job())

    override fun onCreate() {
        super.onCreate()
        val manager = ConnectionManager.getInstance(applicationContext)
        manager.start()

        val notification = buildNotification("Listening for KDE Connect devices")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        serviceScope.launch {
            manager.savedDevice.collect { device ->
                val text = when {
                    device == null -> "Ready to pair"
                    device.isReachable -> "Connected to ${device.name}"
                    else -> "Waiting for ${device.name} on Wi-Fi"
                }
                getSystemService(NotificationManager::class.java)
                    ?.notify(NOTIFICATION_ID, buildNotification(text))
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ConnectionManager.getInstance(applicationContext).start()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(contentText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, LinroidApp.CHANNEL_CONNECTION)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Linroid")
            .setContentText(contentText)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
    }
}
