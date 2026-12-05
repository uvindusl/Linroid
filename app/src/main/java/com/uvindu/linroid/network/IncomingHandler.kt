package com.uvindu.linroid.network

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import com.uvindu.linroid.LinroidApp
import com.uvindu.linroid.MainActivity
import com.uvindu.linroid.R
import com.uvindu.linroid.model.ReceivedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Handles incoming KDE Connect actions sent from Linux -> Phone
 * (Pings, Find My Phone ring, incoming files, URLs, and text).
 */
class IncomingHandler(private val context: Context) {
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private var activeRingtone: Ringtone? = null

    fun showPingNotification(deviceName: String, message: String) {
        postNotification(
            channelId = LinroidApp.CHANNEL_PING,
            notificationId = 3001,
            title = "Ping from $deviceName",
            text = message.ifBlank { "Ping!" }
        )
    }

    /** Starts ringing the phone and returns true while ringing. */
    fun startRinging(deviceName: String): Boolean {
        val current = activeRingtone
        if (current != null && current.isPlaying) {
            stopRinging()
            return false
        }

        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        activeRingtone = RingtoneManager.getRingtone(context, uri)?.apply { play() }

        postNotification(
            channelId = LinroidApp.CHANNEL_PING,
            notificationId = 3002,
            title = "Find My Phone",
            text = "$deviceName is ringing this phone",
            intent = Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_ACTION, ACTION_FIND_PHONE)
                putExtra(EXTRA_DEVICE_NAME, deviceName)
            }
        )
        return true
    }

    fun stopRinging() {
        activeRingtone?.stop()
        activeRingtone = null
        notificationManager?.cancel(3002)
    }

    fun copyToClipboard(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Linroid", text))
    }

    fun handleIncomingShare(deviceName: String, packet: NetworkPacket): String? {
        val body = packet.body

        if (body.has("url")) {
            val url = body.optString("url", "")
            if (url.isNotBlank()) {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                }
                return "Opened link from $deviceName"
            }
        }

        if (body.has("text")) {
            val text = body.optString("text", "")
            if (text.isNotBlank()) {
                copyToClipboard(text)
                postNotification(
                    channelId = LinroidApp.CHANNEL_PING,
                    notificationId = 3003,
                    title = "Text from $deviceName",
                    text = text
                )
                return "Copied shared text from $deviceName"
            }
        }

        return null
    }

    suspend fun receiveIncomingFile(
        deviceName: String,
        packet: NetworkPacket,
        link: LanLink
    ): ReceivedFile? = withContext(Dispatchers.IO) {
        val fileName = packet.body.optString("filename", "linroid_file")
        val port = packet.payloadTransferInfo?.optInt("port", -1) ?: -1
        val size = packet.payloadSize ?: -1L
        if (port <= 0 || size <= 0L) return@withContext null

        val bytes = link.receivePayload(port, size) ?: return@withContext null
        val savedUri = saveToDownloads(fileName, bytes) ?: return@withContext null

        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"

        postNotification(
            channelId = LinroidApp.CHANNEL_FILES,
            notificationId = 3004,
            title = "File received from $deviceName",
            text = "Saved $fileName to Downloads",
            intent = Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_ACTION, ACTION_OPEN_FILE)
                putExtra(EXTRA_FILE_NAME, fileName)
                putExtra(EXTRA_FILE_URI, savedUri.toString())
                putExtra(EXTRA_FILE_MIME, mime)
            }
        )

        ReceivedFile(name = fileName, uri = savedUri, mimeType = mime)
    }

    private fun saveToDownloads(fileName: String, bytes: ByteArray): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return null
                uri
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                dir.mkdirs()
                val file = File(dir, fileName)
                FileOutputStream(file).use { it.write(bytes) }
                Uri.fromFile(file)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun postNotification(
        channelId: String,
        notificationId: Int,
        title: String,
        text: String,
        intent: Intent = Intent(context, MainActivity::class.java)
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .build()

        notificationManager?.notify(notificationId, notification)
    }

    companion object {
        const val EXTRA_ACTION = "linroid_action"
        const val ACTION_FIND_PHONE = "find_phone"
        const val ACTION_OPEN_FILE = "open_file"
        const val EXTRA_DEVICE_NAME = "device_name"
        const val EXTRA_FILE_NAME = "file_name"
        const val EXTRA_FILE_URI = "file_uri"
        const val EXTRA_FILE_MIME = "file_mime"
    }
}
