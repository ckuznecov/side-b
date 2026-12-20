package app.sideb.player.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.OptIn
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommands
import app.sideb.player.MainActivity
import app.sideb.player.data.ArtworkDiskCache
import com.google.common.util.concurrent.ListenableFuture
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var bitmapExecutor: ExecutorService? = null
    private var consecutiveBackgroundErrors = 0

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val isTrustedController = controller.packageName == packageName ||
                controller.packageName == "com.android.systemui" ||
                controller.packageName == "com.android.bluetooth" ||
                controller.packageName.startsWith("com.samsung.") ||
                controller.packageName.startsWith("com.google.android.")

            if (isTrustedController) {
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session).build()
            }

            // Для сторонних внешних контроллеров ограничиваем набор команд базовым управлением
            val restrictedPlayerCommands = Player.Commands.Builder()
                .addAll(
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_GET_METADATA
                )
                .build()

            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(SessionCommands.EMPTY)
                .setAvailablePlayerCommands(restrictedPlayerCommands)
                .build()
        }
    }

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

        val executor = Executors.newSingleThreadExecutor()
        bitmapExecutor = executor

        mediaSession = MediaSession.Builder(this, player)
            .setCallback(sessionCallback)
            .setSessionActivity(sessionActivityPendingIntent)
            .setBitmapLoader(SideBBitmapLoader(applicationContext, executor))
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
        bitmapExecutor?.shutdownNow()
        bitmapExecutor = null
        super.onDestroy()
    }

    private class SideBBitmapLoader(
        private val context: Context,
        private val executor: ExecutorService
    ) : BitmapLoader {

        override fun supportsMimeType(mimeType: String): Boolean {
            return mimeType.startsWith("image/")
        }

        override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
            return CallbackToFutureAdapter.getFuture { completer ->
                try {
                    executor.execute {
                        try {
                            val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size)
                            if (bitmap != null) {
                                completer.set(bitmap)
                            } else {
                                completer.setException(IOException("Failed to decode embedded artwork"))
                            }
                        } catch (t: Throwable) {
                            completer.setException(t)
                        }
                    }
                } catch (t: Throwable) {
                    completer.setException(t)
                }
                "SideBBitmapLoader.decodeBitmap"
            }
        }

        override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
            return CallbackToFutureAdapter.getFuture { completer ->
                try {
                    executor.execute {
                        try {
                            val bitmap = ArtworkDiskCache.loadOrExtractBitmap(
                                context = context,
                                trackUri = uri,
                                highRes = false
                            )
                            if (bitmap != null) {
                                completer.set(bitmap)
                            } else {
                                completer.setException(IOException("No embedded artwork for $uri"))
                            }
                        } catch (t: Throwable) {
                            completer.setException(t)
                        }
                    }
                } catch (t: Throwable) {
                    completer.setException(t)
                }
                "SideBBitmapLoader.loadBitmap"
            }
        }
    }

    companion object {
        private const val MAX_CONSECUTIVE_ERRORS = 3
    }
}
