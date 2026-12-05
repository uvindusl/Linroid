package com.uvindu.linroid

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import kotlin.jvm.java

class LinroidApp : Application() {

    companion object {
        const val CHANNEL_CONNECTION = "kde_connection"
        const val CHANNEL_PING = "kde_ping"
        const val CHANNEL_FILES = "kde_files"
        const val CHANNEL_MEDIA = "kde_media"

        lateinit var appContext: Context private set
    }

    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return

        val connectionChannel = NotificationChannel(
            CHANNEL_CONNECTION,
            "KDE Connection Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps Linroid Connected to Linux devices"
        }

        val pingChannel = NotificationChannel(
            CHANNEL_PING,
            "Pings & Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Incoming pings and Find My Phone alerts"
        }

        val filesChannel = NotificationChannel(
            CHANNEL_FILES,
            "File Transfers",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Progress and completion for shared files"
        }

        val mediaChannel = NotificationChannel(
            CHANNEL_MEDIA,
            "Media Controls",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows Linux Now Playing media controls"
        }

        manager.createNotificationChannels(
            listOf(connectionChannel, pingChannel, filesChannel, mediaChannel)
        )
    }
}