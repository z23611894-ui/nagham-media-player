package com.nagham.best

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class PlaybackService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dao by lazy { (application as NaghamApplication).database.libraryDao() }
    private var previousId: String? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "nagham_playback",
                "تشغيل نغم الأفضل",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "أزرار التشغيل والإشعار المستمر للمقطع الصوتي"
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        player = ExoPlayer.Builder(this).build()
        mediaSession = MediaSession.Builder(this, player).build()
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    player.currentMediaItem?.mediaId?.let { id ->
                        serviceScope.launch { dao.updatePosition(id, 0L) }
                    }
                }
            }

            override fun onMediaItemTransition(
                mediaItem: androidx.media3.common.MediaItem?,
                reason: Int,
            ) {
                val oldId = previousId
                val newId = mediaItem?.mediaId
                if (oldId != null && oldId != newId) {
                    val oldPosition = if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
                        0L else lastPosition
                    serviceScope.launch { dao.updatePosition(oldId, oldPosition) }
                }
                previousId = newId
                lastPosition = 0L
            }
        })
        serviceScope.launch {
            while (isActive) {
                val id = player.currentMediaItem?.mediaId
                if (id != null && player.currentPosition >= 0) {
                    lastPosition = player.currentPosition
                    dao.updatePosition(id, player.currentPosition)
                }
                delay(2_000)
            }
        }
    }

    private var lastPosition = 0L

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        persistCurrentPosition()
        if (!player.isPlaying) stopSelf()
    }

    override fun onDestroy() {
        persistCurrentPosition()
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private fun persistCurrentPosition() {
        val id = player.currentMediaItem?.mediaId ?: return
        val position = player.currentPosition.coerceAtLeast(0)
        runBlocking(Dispatchers.IO) { dao.updatePosition(id, position) }
    }
}
