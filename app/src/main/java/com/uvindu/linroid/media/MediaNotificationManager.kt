package com.uvindu.linroid.media

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import androidx.core.content.ContextCompat
import com.uvindu.linroid.LinroidApp
import com.uvindu.linroid.MainActivity
import com.uvindu.linroid.R
import com.uvindu.linroid.model.MprisState

/**
 * Publishes Linux MPRIS "Now Playing" state to Android's system MediaSession
 * and notification shade / lock screen.
 */
class MediaNotificationManager(
    private val context: Context,
    private val onAction: (String) -> Unit
) {
    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    private var lastTitle: String? = null
    private var lastArtist: String? = null
    private var lastIsPlaying: Boolean? = null
    private var lastArtHash: Int? = null
    private var lastNotifyTimeMs: Long = 0L

    private val mediaSession = MediaSession(context, "LinroidMpris").apply {
        setCallback(object : MediaSession.Callback() {
            override fun onPlay() {
                onAction("PlayPause")
            }

            override fun onPause() {
                onAction("PlayPause")
            }

            override fun onSkipToNext() {
                onAction("Next")
            }

            override fun onSkipToPrevious() {
                onAction("Previous")
            }
        })
        isActive = true
    }

    fun update(state: MprisState) {
        if (state.selectedPlayer == null || state.title.isBlank()) {
            dismiss()
            return
        }

        val artHash = state.albumArtBytes?.contentHashCode()
        val unchanged = state.title == lastTitle &&
            state.artist == lastArtist &&
            state.isPlaying == lastIsPlaying &&
            artHash == lastArtHash
        if (unchanged) return

        val now = System.currentTimeMillis()
        val playStateOrTrackChanged = state.title != lastTitle || state.isPlaying != lastIsPlaying
        if (!playStateOrTrackChanged && now - lastNotifyTimeMs < 400L) return

        lastTitle = state.title
        lastArtist = state.artist
        lastIsPlaying = state.isPlaying
        lastArtHash = artHash
        lastNotifyTimeMs = now

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val bitmap = state.albumArtBytes?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }

        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, state.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, state.artist.ifBlank { state.selectedPlayer })
            .apply {
                if (bitmap != null) {
                    putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bitmap)
                }
            }
            .build()

        val playbackState = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS
            )
            .setState(
                if (state.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                if (state.isPlaying) 1f else 0f
            )
            .build()

        mediaSession.setMetadata(metadata)
        mediaSession.setPlaybackState(playbackState)
        mediaSession.isActive = true

        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(context, LinroidApp.CHANNEL_MEDIA)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(state.title)
            .setContentText(state.artist.ifBlank { state.selectedPlayer })
            .setContentIntent(openAppIntent)
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
            )
            .setOngoing(state.isPlaying)
            .build()

        notificationManager?.notify(NOTIFICATION_ID, notification)
    }

    fun dismiss() {
        lastTitle = null
        lastArtist = null
        lastIsPlaying = null
        lastArtHash = null
        notificationManager?.cancel(NOTIFICATION_ID)
    }

    fun release() {
        dismiss()
        mediaSession.isActive = false
        mediaSession.release()
    }

    companion object {
        private const val NOTIFICATION_ID = 2001
    }
}
