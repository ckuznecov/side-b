package app.sideb.player.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.sideb.player.MainActivity

class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var consecutiveBackgroundErrors = 0

    private val backgroundErrorListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                consecutiveBackgroundErrors = 0
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                consecutiveBackgroundErrors = 0
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val session = mediaSession ?: return
            val player = session.player

            // Если активен контроллер самого приложения, пропуск и Snackbar обрабатывает PlayerViewModel
            val isAppUiConnected = session.connectedControllers.any { controller ->
                controller.packageName == packageName
            }
            if (isAppUiConnected) {
                consecutiveBackgroundErrors = 0
                return
            }

            consecutiveBackgroundErrors += 1
            val maxSkips = minOf(MAX_CONSECUTIVE_ERRORS, (player.mediaItemCount - 1).coerceAtLeast(0))
            val canSkip = player.mediaItemCount > 1 &&
                consecutiveBackgroundErrors <= maxSkips &&
                player.hasNextMediaItem()

            if (canSkip) {
                player.seekToNext()
                player.prepare()
                player.play()
            } else {
                consecutiveBackgroundErrors = 0
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addListener(backgroundErrorListener)

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null ||
            !player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.removeListener(backgroundErrorListener)
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        private const val MAX_CONSECUTIVE_ERRORS = 3
    }
}
