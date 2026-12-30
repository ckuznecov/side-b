package app.sideb.player.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionResult
import app.sideb.player.MainActivity
import app.sideb.player.data.ArtworkDiskCache
import app.sideb.player.data.AudioSettings
import app.sideb.player.data.SideBNetwork
import app.sideb.player.sideBApp
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.pow

enum class SleepTimerMode {
    OFF,
    TIMED,
    END_OF_TRACK
}

data class SleepTimerState(
    val mode: SleepTimerMode = SleepTimerMode.OFF,
    val remainingMs: Long = 0L,
    val isFadingOut: Boolean = false
) {
    val isActive: Boolean
        get() = mode != SleepTimerMode.OFF
}

object PlaybackRuntimeBridge {
    private val _sleepTimerState = MutableStateFlow(SleepTimerState())
    val sleepTimerState: StateFlow<SleepTimerState> = _sleepTimerState.asStateFlow()

    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    private val _equalizerHardwareInfo = MutableStateFlow(EqualizerHardwareInfo())
    val equalizerHardwareInfo: StateFlow<EqualizerHardwareInfo> = _equalizerHardwareInfo.asStateFlow()

    private val _visualizerBars = MutableStateFlow(FloatArray(AudioSpectrumSink.BAR_COUNT))
    val visualizerBars: StateFlow<FloatArray> = _visualizerBars.asStateFlow()

    private val visualizerActive = AtomicBoolean(false)

    fun setVisualizerActive(active: Boolean) {
        visualizerActive.set(active)
        if (!active) {
            clearVisualizerBars()
        }
    }

    internal fun isVisualizerActive(): Boolean = visualizerActive.get()

    internal fun updateVisualizerBars(bars: FloatArray) {
        _visualizerBars.value = bars
    }

    internal fun clearVisualizerBars() {
        _visualizerBars.value = FloatArray(AudioSpectrumSink.BAR_COUNT)
    }

    internal fun updateSleepTimer(state: SleepTimerState) {
        _sleepTimerState.value = state
    }

    internal fun updateAudioSessionId(sessionId: Int) {
        _audioSessionId.value = sessionId
    }

    internal fun updateEqualizerHardwareInfo(info: EqualizerHardwareInfo) {
        _equalizerHardwareInfo.value = info
    }
}

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private var bitmapExecutor: ExecutorService? = null
    private var audioEffectsManager: AudioEffectsManager? = null
    private var serviceScope: CoroutineScope? = null

    private var currentAudioSettings: AudioSettings = AudioSettings()
    private var consecutiveBackgroundErrors = 0
    private var sleepTimerJob: Job? = null
    private var volumeFadeJob: Job? = null
    private var gaplessPauseJob: Job? = null
    private var isInternalFadePause = false
    private var isGaplessPauseInProgress = false
    private var isExpectingInternalGaplessPause = false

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
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(SessionCommand(CMD_SET_SLEEP_TIMER, Bundle.EMPTY))
                    .add(SessionCommand(CMD_CANCEL_SLEEP_TIMER, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SMOOTH_TOGGLE_PLAY_PAUSE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_STOP_AND_CLEAR, Bundle.EMPTY))
                    .build()

                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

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

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                CMD_SET_SLEEP_TIMER -> {
                    val endOfTrack = args.getBoolean(ARG_END_OF_TRACK, false)
                    val durationMs = args.getLong(ARG_DURATION_MS, 0L)
                    if (endOfTrack) {
                        startEndOfTrackSleepTimer()
                    } else if (durationMs > 0L) {
                        startTimedSleepTimer(durationMs)
                    }
                }

                CMD_CANCEL_SLEEP_TIMER -> {
                    cancelSleepTimer(restoreVolume = true)
                }

                CMD_SMOOTH_TOGGLE_PLAY_PAUSE -> {
                    handleSmoothTogglePlayPause()
                }

                CMD_STOP_AND_CLEAR -> {
                    handleStopAndClear()
                }
            }
            return CallbackToFutureAdapter.getFuture { completer ->
                completer.set(SessionResult(SessionResult.RESULT_SUCCESS))
                "PlaybackService.onCustomCommand"
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
                PlaybackRuntimeBridge.updateAudioSessionId(audioSessionId)
                audioEffectsManager?.attachToSession(audioSessionId)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                consecutiveBackgroundErrors = 0
            }
            if (playbackState == Player.STATE_ENDED &&
                PlaybackRuntimeBridge.sleepTimerState.value.mode == SleepTimerMode.END_OF_TRACK
            ) {
                cancelSleepTimer(restoreVolume = true)
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (isGaplessPauseInProgress && !isExpectingInternalGaplessPause) {
                cancelGaplessPause()
            }
            if (!playWhenReady &&
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                PlaybackRuntimeBridge.sleepTimerState.value.mode == SleepTimerMode.END_OF_TRACK
            ) {
                cancelSleepTimer(restoreVolume = true)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val player = exoPlayer ?: return
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && isGaplessPauseInProgress) {
                cancelGaplessPause()
                return
            }
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                !currentAudioSettings.gaplessEnabled &&
                player.playWhenReady &&
                !isGaplessPauseInProgress &&
                PlaybackRuntimeBridge.sleepTimerState.value.mode != SleepTimerMode.END_OF_TRACK
            ) {
                triggerNonGaplessTrackGap(player)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val player = exoPlayer ?: return
            if (isPlaying) {
                consecutiveBackgroundErrors = 0
                if (!PlaybackRuntimeBridge.sleepTimerState.value.isFadingOut &&
                    volumeFadeJob?.isActive != true &&
                    player.volume < 0.99f
                ) {
                    player.volume = 1f
                }
            } else {
                PlaybackRuntimeBridge.clearVisualizerBars()
                if (!isInternalFadePause && !isGaplessPauseInProgress) {
                    volumeFadeJob?.cancel()
                    if (!PlaybackRuntimeBridge.sleepTimerState.value.isFadingOut) {
                        player.volume = 1f
                    }
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val session = mediaSession ?: return
            val player = session.player
            cancelGaplessPause()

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
                hasDistinctNextTrack(player)

            if (canSkip) {
                advanceToDistinctNextTrack(player)
                player.prepare()
                player.play()
            } else {
                consecutiveBackgroundErrors = 0
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        serviceScope = scope

        val spectrumSink = AudioSpectrumSink(
            isActiveProvider = { PlaybackRuntimeBridge.isVisualizerActive() },
            onBandsUpdated = { bars -> PlaybackRuntimeBridge.updateVisualizerBars(bars) }
        )

        val renderersFactory = object : DefaultRenderersFactory(this@PlaybackService) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf<AudioProcessor>(TeeAudioProcessor(spectrumSink)))
                    .build()
            }
        }

        val httpDataSourceFactory = OkHttpMediaDataSource.Factory(
            client = SideBNetwork.streamingClient,
            userAgent = SideBNetwork.USER_AGENT
        )

        val dataSourceFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        exoPlayer = player
        player.addListener(playerListener)

        val effects = AudioEffectsManager(applicationContext)
        audioEffectsManager = effects

        scope.launch {
            effects.hardwareInfo.collectLatest { info ->
                PlaybackRuntimeBridge.updateEqualizerHardwareInfo(info)
            }
        }

        val initialSessionId = player.audioSessionId
        if (initialSessionId != C.AUDIO_SESSION_ID_UNSET && initialSessionId > 0) {
            PlaybackRuntimeBridge.updateAudioSessionId(initialSessionId)
            effects.attachToSession(initialSessionId)
        }

        val preferences = applicationContext.sideBApp.preferencesRepository
        scope.launch {
            preferences.audioSettingsFlow.collectLatest { settings ->
                currentAudioSettings = settings
                applyAudioSettings(settings)
            }
        }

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

    private fun applyAudioSettings(settings: AudioSettings) {
        val player = exoPlayer
        if (player != null) {
            val safeSpeed = settings.playbackSpeed.coerceIn(
                AudioSettings.MIN_SPEED,
                AudioSettings.MAX_SPEED
            )
            if (player.playbackParameters.speed != safeSpeed) {
                player.setPlaybackSpeed(safeSpeed)
            }
        }
        audioEffectsManager?.applySettings(settings)
    }

    private fun handleSmoothTogglePlayPause() {
        val player = exoPlayer ?: return
        cancelGaplessPause()

        if (player.isPlaying) {
            if (!currentAudioSettings.smoothFadeEnabled) {
                volumeFadeJob?.cancel()
                player.pause()
                player.volume = 1f
                return
            }

            volumeFadeJob?.cancel()
            volumeFadeJob = serviceScope?.launch {
                isInternalFadePause = true
                try {
                    val startVolume = player.volume.coerceIn(0f, 1f)
                    val steps = 16
                    val stepDelayMs = SMOOTH_PAUSE_FADE_MS / steps
                    for (i in 1..steps) {
                        if (!player.isPlaying) break
                        val fraction = 1f - (i.toFloat() / steps.toFloat())
                        player.volume = (startVolume * fraction).coerceIn(0f, 1f)
                        delay(stepDelayMs)
                    }
                    player.pause()
                } finally {
                    isInternalFadePause = false
                    player.volume = 1f
                }
            }
        } else {
            if (player.mediaItemCount == 0) return
            consecutiveBackgroundErrors = 0
            when (player.playbackState) {
                Player.STATE_IDLE -> player.prepare()
                Player.STATE_ENDED -> player.seekTo(0L)
            }

            if (!currentAudioSettings.smoothFadeEnabled) {
                volumeFadeJob?.cancel()
                player.volume = 1f
                player.play()
                return
            }

            volumeFadeJob?.cancel()
            volumeFadeJob = serviceScope?.launch {
                val targetVolume = computeSleepTimerVolumeMultiplier()
                player.volume = 0f
                player.play()
                val steps = 18
                val stepDelayMs = SMOOTH_PLAY_FADE_MS / steps
                for (i in 1..steps) {
                    if (!player.playWhenReady) break
                    val fraction = i.toFloat() / steps.toFloat()
                    val desired = (targetVolume * fraction).coerceIn(0f, 1f)
                    player.volume = desired
                    delay(stepDelayMs)
                }
                player.volume = computeSleepTimerVolumeMultiplier()
            }
        }
    }

    private fun handleStopAndClear() {
        val player = exoPlayer ?: return
        cancelSleepTimer(restoreVolume = true)
        volumeFadeJob?.cancel()
        cancelGaplessPause()
        isInternalFadePause = false
        consecutiveBackgroundErrors = 0
        PlaybackRuntimeBridge.clearVisualizerBars()
        player.playWhenReady = false
        player.stop()
        player.clearMediaItems()
        player.volume = 1f
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    private fun triggerNonGaplessTrackGap(player: ExoPlayer) {
        cancelGaplessPause()
        val expectedIndex = player.currentMediaItemIndex
        gaplessPauseJob = serviceScope?.launch {
            isGaplessPauseInProgress = true
            try {
                isExpectingInternalGaplessPause = true
                try {
                    player.pause()
                } finally {
                    isExpectingInternalGaplessPause = false
                }
                delay(NON_GAPLESS_GAP_MS)
                if (isGaplessPauseInProgress &&
                    player.mediaItemCount > 0 &&
                    player.currentMediaItemIndex == expectedIndex &&
                    PlaybackRuntimeBridge.sleepTimerState.value.mode != SleepTimerMode.END_OF_TRACK
                ) {
                    player.volume = computeSleepTimerVolumeMultiplier()
                    isExpectingInternalGaplessPause = true
                    try {
                        player.play()
                    } finally {
                        isExpectingInternalGaplessPause = false
                    }
                }
            } finally {
                isGaplessPauseInProgress = false
                isExpectingInternalGaplessPause = false
            }
        }
    }

    private fun cancelGaplessPause() {
        gaplessPauseJob?.cancel()
        gaplessPauseJob = null
        isGaplessPauseInProgress = false
        isExpectingInternalGaplessPause = false
    }

    private fun hasDistinctNextTrack(player: Player): Boolean {
        if (!player.hasNextMediaItem()) return false
        if (player.repeatMode == Player.REPEAT_MODE_ONE) {
            return player.currentMediaItemIndex < player.mediaItemCount - 1
        }
        return true
    }

    private fun advanceToDistinctNextTrack(player: Player) {
        if (player.repeatMode == Player.REPEAT_MODE_ONE &&
            player.currentMediaItemIndex + 1 < player.mediaItemCount
        ) {
            player.seekToDefaultPosition(player.currentMediaItemIndex + 1)
        } else {
            player.seekToNext()
        }
    }

    private fun startTimedSleepTimer(durationMs: Long) {
        val player = exoPlayer ?: return
        cancelSleepTimer(restoreVolume = true)

        val endElapsedMs = SystemClock.elapsedRealtime() + durationMs
        val fadeWindowMs = minOf(SLEEP_TIMED_FADE_OUT_MS, (durationMs / 2L).coerceAtLeast(1_000L))

        PlaybackRuntimeBridge.updateSleepTimer(
            SleepTimerState(
                mode = SleepTimerMode.TIMED,
                remainingMs = durationMs,
                isFadingOut = false
            )
        )

        sleepTimerJob = serviceScope?.launch {
            while (isActive) {
                val remaining = (endElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                val fading = remaining in 1L..fadeWindowMs

                PlaybackRuntimeBridge.updateSleepTimer(
                    SleepTimerState(
                        mode = SleepTimerMode.TIMED,
                        remainingMs = remaining,
                        isFadingOut = fading
                    )
                )

                if (remaining <= 0L) {
                    volumeFadeJob?.cancel()
                    player.pause()
                    player.volume = 1f
                    PlaybackRuntimeBridge.updateSleepTimer(SleepTimerState())
                    break
                }

                if (fading && player.isPlaying) {
                    val linear = (remaining.toFloat() / fadeWindowMs.toFloat()).coerceIn(0f, 1f)
                    player.volume = linear.pow(1.4f)
                    delay(100L)
                } else {
                    if (!fading && volumeFadeJob?.isActive != true && player.volume < 0.99f) {
                        player.volume = 1f
                    }
                    delay(500L)
                }
            }
        }
    }

    private fun startEndOfTrackSleepTimer() {
        val player = exoPlayer ?: return
        cancelSleepTimer(restoreVolume = true)

        player.pauseAtEndOfMediaItems = true
        PlaybackRuntimeBridge.updateSleepTimer(
            SleepTimerState(
                mode = SleepTimerMode.END_OF_TRACK,
                remainingMs = 0L,
                isFadingOut = false
            )
        )

        sleepTimerJob = serviceScope?.launch {
            while (isActive) {
                val rawDur = player.duration
                val speed = player.playbackParameters.speed.coerceAtLeast(0.5f)
                val remainingTrackMs = if (rawDur != C.TIME_UNSET && rawDur > 0L) {
                    ((rawDur - player.currentPosition).coerceAtLeast(0L) / speed).toLong()
                } else {
                    0L
                }

                val canFade = rawDur != C.TIME_UNSET && rawDur > 15_000L
                val fading = canFade && player.isPlaying && remainingTrackMs in 1L..SLEEP_EOT_FADE_OUT_MS

                PlaybackRuntimeBridge.updateSleepTimer(
                    SleepTimerState(
                        mode = SleepTimerMode.END_OF_TRACK,
                        remainingMs = remainingTrackMs,
                        isFadingOut = fading
                    )
                )

                if (fading) {
                    val linear = (remainingTrackMs.toFloat() / SLEEP_EOT_FADE_OUT_MS.toFloat())
                        .coerceIn(0f, 1f)
                    player.volume = linear.pow(1.3f)
                    delay(100L)
                } else {
                    if (volumeFadeJob?.isActive != true && player.volume < 0.99f) {
                        player.volume = 1f
                    }
                    delay(400L)
                }
            }
        }
    }

    private fun cancelSleepTimer(restoreVolume: Boolean) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        exoPlayer?.let { player ->
            player.pauseAtEndOfMediaItems = false
            if (restoreVolume && volumeFadeJob?.isActive != true) {
                player.volume = 1f
            }
        }
        PlaybackRuntimeBridge.updateSleepTimer(SleepTimerState())
    }

    private fun computeSleepTimerVolumeMultiplier(): Float {
        val state = PlaybackRuntimeBridge.sleepTimerState.value
        if (!state.isFadingOut) return 1f
        val window = if (state.mode == SleepTimerMode.END_OF_TRACK) {
            SLEEP_EOT_FADE_OUT_MS
        } else {
            SLEEP_TIMED_FADE_OUT_MS
        }
        return (state.remainingMs.toFloat() / window.toFloat()).coerceIn(0.05f, 1f)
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
        PlaybackRuntimeBridge.clearVisualizerBars()
        cancelSleepTimer(restoreVolume = false)
        volumeFadeJob?.cancel()
        cancelGaplessPause()
        audioEffectsManager?.release()
        audioEffectsManager = null
        PlaybackRuntimeBridge.updateAudioSessionId(0)

        mediaSession?.run {
            player.removeListener(playerListener)
            player.release()
            release()
            mediaSession = null
        }
        exoPlayer = null
        serviceScope?.cancel()
        serviceScope = null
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
                                completer.setException(IOException("No artwork for $uri"))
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
        const val CMD_SET_SLEEP_TIMER = "app.sideb.player.CMD_SET_SLEEP_TIMER"
        const val CMD_CANCEL_SLEEP_TIMER = "app.sideb.player.CMD_CANCEL_SLEEP_TIMER"
        const val CMD_SMOOTH_TOGGLE_PLAY_PAUSE = "app.sideb.player.CMD_SMOOTH_TOGGLE_PLAY_PAUSE"
        const val CMD_STOP_AND_CLEAR = "app.sideb.player.CMD_STOP_AND_CLEAR"
        const val ARG_DURATION_MS = "arg_duration_ms"
        const val ARG_END_OF_TRACK = "arg_end_of_track"

        private const val MAX_CONSECUTIVE_ERRORS = 3
        private const val SMOOTH_PAUSE_FADE_MS = 320L
        private const val SMOOTH_PLAY_FADE_MS = 380L
        private const val NON_GAPLESS_GAP_MS = 320L
        private const val SLEEP_TIMED_FADE_OUT_MS = 10_000L
        private const val SLEEP_EOT_FADE_OUT_MS = 4_000L
    }
}
