package app.sideb.player.player

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import app.sideb.player.R
import app.sideb.player.data.AudioSettings
import app.sideb.player.data.OnlineAggregatedSearchResult
import app.sideb.player.data.OnlineMusicAggregator
import app.sideb.player.data.OnlineTrack
import app.sideb.player.data.OnlineTrackSource
import app.sideb.player.data.PreferencesRepository
import app.sideb.player.data.Track
import app.sideb.player.data.normalizeTrackMatchKey
import app.sideb.player.ui.theme.ArtworkColorExtractor
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

data class QueueItem(
    val uid: Long,
    val index: Int,
    val trackId: Long,
    val stableKey: String,
    val title: String,
    val artist: String,
    val albumId: Long,
    val trackUri: Uri?,
    val artworkUri: Uri? = null,
    val isOnline: Boolean = false,
    val durationMs: Long
)

data class RemovedQueueEntry(
    val index: Int,
    val mediaItem: MediaItem,
    val title: String,
    val uid: Long
)

data class PlaybackUiState(
    val isConnected: Boolean = false,
    val currentTrackId: Long? = null,
    val currentTrackKey: String? = null,
    val currentOnlineTrackId: Long? = null,
    val currentOnlineTrack: OnlineTrack? = null,
    val isCurrentTrackOnline: Boolean = false,
    val currentTitle: String = "",
    val currentArtist: String = "",
    val currentAlbum: String = "",
    val currentAlbumId: Long = 0L,
    val currentTrackUri: Uri? = null,
    val currentArtworkUri: Uri? = null,
    val currentFolderPath: String = "",
    val currentSizeBytes: Long = 0L,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val currentIndex: Int = -1,
    val queueSize: Int = 0,
    val queue: List<QueueItem> = emptyList(),
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val audioSettings: AudioSettings = AudioSettings(),
    val audioSessionId: Int = 0,
    val equalizerHardwareInfo: EqualizerHardwareInfo = EqualizerHardwareInfo(),
    val dynamicAccentColor: Color? = null
) {
    val hasActiveTrack: Boolean
        get() = currentTrackId != null || !currentTrackKey.isNullOrBlank()

    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

private data class PendingPlayRequest(
    val tracks: List<Track>,
    val startIndex: Int,
    val queueSourceId: String,
    val enableShuffle: Boolean
)

private data class PendingOnlinePlayRequest(
    val tracks: List<OnlineTrack>,
    val startIndex: Int,
    val queueSourceId: String
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = PreferencesRepository(application)
    private val onlineAggregator: OnlineMusicAggregator by lazy {
        OnlineMusicAggregator(application)
    }

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val _errorEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val errorEvents: SharedFlow<String> = _errorEvents.asSharedFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressTickerJob: Job? = null
    private var queueLoadJob: Job? = null
    private var accentExtractJob: Job? = null
    private var playRecordJob: Job? = null
    private var onlineRefreshJob: Job? = null
    private var pendingPlayRequest: PendingPlayRequest? = null
    private var pendingOnlinePlayRequest: PendingOnlinePlayRequest? = null

    private var isBatchLoadingQueue = false
    private var isQueueShuffled = false
    private var originalUnshuffledItems: List<MediaItem> = emptyList()
    private var activeQueueSourceId: String? = null
    private var activeQueueTrackIds: List<Long> = emptyList()
    private var lastPlayTriggerElapsedMs = 0L
    private var lastPersistElapsedMs = 0L
    private var consecutiveErrorCount = 0
    private var hasAttemptedRestore = false

    private var dynamicColorsEnabled = true
    private var lastAccentTrackUri: Uri? = null
    private var lastRecordedPlayUid = -1L
    private var pendingRecordUid = -1L
    private val attemptedOnlineRefreshUids = HashSet<Long>()

    private val uidGenerator = AtomicLong(1L)

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                consecutiveErrorCount = 0
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                consecutiveErrorCount = 0
                mediaController?.let { schedulePlayRecordIfNeeded(it) }
            } else {
                playRecordJob?.cancel()
                pendingRecordUid = -1L
                persistPlaybackStateNow()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            playRecordJob?.cancel()
            pendingRecordUid = -1L
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                lastRecordedPlayUid = -1L
            }
            persistPlaybackStateNow()
            mediaController?.let { controller ->
                if (controller.isPlaying) {
                    schedulePlayRecordIfNeeded(controller)
                }
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            persistPlaybackStateNow()
        }

        override fun onPlayerError(error: PlaybackException) {
            handlePlaybackError(error)
        }

        override fun onEvents(player: Player, events: Player.Events) {
            val shouldRefreshQueue = !isBatchLoadingQueue &&
                events.contains(Player.EVENT_TIMELINE_CHANGED)
            syncStateFromPlayer(player, refreshQueue = shouldRefreshQueue)
        }
    }

    init {
        observeAudioAndRuntimeState()
        connectToPlaybackService()
    }

    private fun observeAudioAndRuntimeState() {
        viewModelScope.launch {
            preferences.audioSettingsFlow.collectLatest { settings ->
                _uiState.update { it.copy(audioSettings = settings) }
                mediaController?.let { controller ->
                    if (controller.playbackParameters.speed != settings.playbackSpeed) {
                        controller.setPlaybackSpeed(settings.playbackSpeed)
                    }
                }
            }
        }

        viewModelScope.launch {
            preferences.preferencesFlow
                .map { it.dynamicColorsEnabled }
                .distinctUntilChanged()
                .collectLatest { enabled ->
                    dynamicColorsEnabled = enabled
                    val state = _uiState.value
                    val accentUri = if (state.isCurrentTrackOnline) {
                        state.currentArtworkUri
                    } else {
                        state.currentTrackUri
                    }
                    refreshDynamicAccent(
                        trackUri = accentUri,
                        force = true
                    )
                }
        }

        viewModelScope.launch {
            PlaybackRuntimeBridge.sleepTimerState.collectLatest { timerState ->
                _uiState.update { it.copy(sleepTimer = timerState) }
            }
        }

        viewModelScope.launch {
            PlaybackRuntimeBridge.audioSessionId.collectLatest { sessionId ->
                _uiState.update { it.copy(audioSessionId = sessionId) }
            }
        }

        viewModelScope.launch {
            PlaybackRuntimeBridge.equalizerHardwareInfo.collectLatest { info ->
                _uiState.update { it.copy(equalizerHardwareInfo = info) }
            }
        }
    }

    private fun connectToPlaybackService() {
        val context = getApplication<Application>()
        val sessionToken = SessionToken(
            context,
            ComponentName(context, PlaybackService::class.java)
        )

        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future

        future.addListener(
            {
                val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
                mediaController = controller
                if (controller.shuffleModeEnabled) {
                    controller.shuffleModeEnabled = false
                }
                val desiredSpeed = _uiState.value.audioSettings.playbackSpeed
                if (controller.playbackParameters.speed != desiredSpeed) {
                    controller.setPlaybackSpeed(desiredSpeed)
                }
                controller.addListener(playerListener)
                syncStateFromPlayer(controller, refreshQueue = true)

                val pendingOnline = pendingOnlinePlayRequest
                val pending = pendingPlayRequest
                pendingOnlinePlayRequest = null
                pendingPlayRequest = null

                if (pendingOnline != null) {
                    startOnlineQueue(
                        controller = controller,
                        tracks = pendingOnline.tracks,
                        startIndex = pendingOnline.startIndex,
                        queueSourceId = pendingOnline.queueSourceId
                    )
                } else if (pending != null) {
                    if (pending.enableShuffle) {
                        startShuffledQueue(controller, pending.tracks, pending.queueSourceId)
                    } else {
                        startOrderedQueue(
                            controller = controller,
                            tracks = pending.tracks,
                            startIndex = pending.startIndex,
                            queueSourceId = pending.queueSourceId
                        )
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun restoreLastPlaybackIfNeeded(availableTracks: List<Track>) {
        if (hasAttemptedRestore || availableTracks.isEmpty()) return
        val controller = mediaController ?: return
        if (controller.mediaItemCount > 0) {
            hasAttemptedRestore = true
            return
        }
        hasAttemptedRestore = true

        viewModelScope.launch {
            val snapshot = runCatching { preferences.readPlaybackSnapshot() }.getOrNull()
                ?: return@launch
            val savedKey = snapshot.lastTrackKey ?: return@launch
            val targetIndex = availableTracks.indexOfFirst { it.stableKey == savedKey }
            if (targetIndex < 0) return@launch

            val safeRepeat = when (snapshot.lastRepeatMode) {
                Player.REPEAT_MODE_ALL, Player.REPEAT_MODE_ONE -> snapshot.lastRepeatMode
                else -> Player.REPEAT_MODE_OFF
            }
            controller.repeatMode = safeRepeat
            controller.shuffleModeEnabled = false
            isQueueShuffled = false
            activeQueueSourceId = snapshot.lastQueueSourceId ?: "restored"
            activeQueueTrackIds = availableTracks.map { it.id }

            val mediaItems = withContext(Dispatchers.Default) {
                availableTracks.map { it.toMediaItem() }
            }
            val startPos = snapshot.lastPositionMs.coerceIn(
                0L,
                availableTracks[targetIndex].durationMs.coerceAtLeast(0L)
            )

            applyMediaItemsInBatches(
                controller = controller,
                mediaItems = mediaItems,
                startIndex = targetIndex,
                startPositionMs = startPos,
                autoPlay = false
            )
        }
    }

    fun stopAndClearPlayback() {
        hasAttemptedRestore = true
        pendingPlayRequest = null
        pendingOnlinePlayRequest = null
        queueLoadJob?.cancel()
        progressTickerJob?.cancel()
        accentExtractJob?.cancel()
        playRecordJob?.cancel()
        onlineRefreshJob?.cancel()
        isBatchLoadingQueue = false
        isQueueShuffled = false
        originalUnshuffledItems = emptyList()
        activeQueueSourceId = null
        activeQueueTrackIds = emptyList()
        consecutiveErrorCount = 0
        lastAccentTrackUri = null
        pendingRecordUid = -1L
        attemptedOnlineRefreshUids.clear()

        val controller = mediaController
        if (controller != null) {
            val stopCmd = SessionCommand(PlaybackService.CMD_STOP_AND_CLEAR, Bundle.EMPTY)
            if (controller.isSessionCommandAvailable(stopCmd)) {
                controller.sendCustomCommand(stopCmd, Bundle.EMPTY)
            } else {
                cancelSleepTimer()
                controller.playWhenReady = false
                controller.stop()
                controller.clearMediaItems()
            }
        }

        _uiState.update { prev ->
            prev.copy(
                currentTrackId = null,
                currentTrackKey = null,
                currentOnlineTrackId = null,
                currentOnlineTrack = null,
                isCurrentTrackOnline = false,
                currentTitle = "",
                currentArtist = "",
                currentAlbum = "",
                currentAlbumId = 0L,
                currentTrackUri = null,
                currentArtworkUri = null,
                currentFolderPath = "",
                currentSizeBytes = 0L,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L,
                hasPrevious = false,
                hasNext = false,
                shuffleEnabled = false,
                currentIndex = -1,
                queueSize = 0,
                queue = emptyList(),
                dynamicAccentColor = null
            )
        }
    }

    fun playTracks(
        tracks: List<Track>,
        startIndex: Int,
        queueSourceId: String = "default"
    ) {
        if (tracks.isEmpty()) return
        if (!allowPlayTrigger()) return

        val safeIndex = startIndex.coerceIn(tracks.indices)
        val controller = mediaController
        if (controller == null) {
            pendingOnlinePlayRequest = null
            pendingPlayRequest = PendingPlayRequest(
                tracks = tracks,
                startIndex = safeIndex,
                queueSourceId = queueSourceId,
                enableShuffle = false
            )
            return
        }

        val targetTrack = tracks[safeIndex]
        val requestedIds = tracks.map { it.id }
        val isSameOrderedContext = !isBatchLoadingQueue &&
            !isQueueShuffled &&
            activeQueueSourceId == queueSourceId &&
            activeQueueTrackIds == requestedIds &&
            controller.mediaItemCount == tracks.size

        if (isSameOrderedContext && controller.mediaItemCount > 0) {
            if (_uiState.value.currentTrackId == targetTrack.id &&
                controller.currentMediaItemIndex == safeIndex
            ) {
                togglePlayPause()
                return
            }

            if (safeIndex in 0 until controller.mediaItemCount &&
                controller.getMediaItemAt(safeIndex).mediaId == targetTrack.id.toString()
            ) {
                consecutiveErrorCount = 0
                controller.seekToDefaultPosition(safeIndex)
                if (controller.playbackState == Player.STATE_IDLE) {
                    controller.prepare()
                }
                controller.play()
                syncStateFromPlayer(controller, refreshQueue = false)
                return
            }
        }

        startOrderedQueue(
            controller = controller,
            tracks = tracks,
            startIndex = safeIndex,
            queueSourceId = queueSourceId
        )
    }

    fun playOnlineTracks(
        tracks: List<OnlineTrack>,
        startIndex: Int,
        queueSourceId: String = "online_search"
    ) {
        if (tracks.isEmpty()) return
        if (!allowPlayTrigger()) return

        val safeIndex = startIndex.coerceIn(tracks.indices)
        val controller = mediaController
        if (controller == null) {
            pendingPlayRequest = null
            pendingOnlinePlayRequest = PendingOnlinePlayRequest(
                tracks = tracks,
                startIndex = safeIndex,
                queueSourceId = queueSourceId
            )
            return
        }

        val targetTrack = tracks[safeIndex]
        val requestedIds = tracks.map { -it.id }
        val isSameOrderedContext = !isBatchLoadingQueue &&
            !isQueueShuffled &&
            activeQueueSourceId == queueSourceId &&
            activeQueueTrackIds == requestedIds &&
            controller.mediaItemCount == tracks.size

        if (isSameOrderedContext && controller.mediaItemCount > 0) {
            if (_uiState.value.currentTrackKey == targetTrack.stableKey &&
                controller.currentMediaItemIndex == safeIndex
            ) {
                togglePlayPause()
                return
            }

            if (safeIndex in 0 until controller.mediaItemCount &&
                controller.getMediaItemAt(safeIndex).mediaId == (-targetTrack.id).toString()
            ) {
                consecutiveErrorCount = 0
                controller.seekToDefaultPosition(safeIndex)
                if (controller.playbackState == Player.STATE_IDLE) {
                    controller.prepare()
                }
                controller.play()
                syncStateFromPlayer(controller, refreshQueue = false)
                return
            }
        }

        startOnlineQueue(
            controller = controller,
            tracks = tracks,
            startIndex = safeIndex,
            queueSourceId = queueSourceId
        )
    }

    fun playShuffled(
        tracks: List<Track>,
        queueSourceId: String = "default"
    ) {
        if (tracks.isEmpty()) return
        if (!allowPlayTrigger()) return

        val controller = mediaController
        if (controller == null) {
            pendingOnlinePlayRequest = null
            pendingPlayRequest = PendingPlayRequest(
                tracks = tracks,
                startIndex = 0,
                queueSourceId = queueSourceId,
                enableShuffle = true
            )
            return
        }

        startShuffledQueue(controller, tracks, queueSourceId)
    }

    fun playNext(track: Track) {
        val controller = mediaController
        if (controller == null) {
            pendingOnlinePlayRequest = null
            pendingPlayRequest = PendingPlayRequest(
                tracks = listOf(track),
                startIndex = 0,
                queueSourceId = "single_next",
                enableShuffle = false
            )
            return
        }

        if (controller.mediaItemCount == 0) {
            startOrderedQueue(controller, listOf(track), 0, "single_next")
            return
        }

        val mediaItem = track.toMediaItem()
        val insertIndex = (controller.currentMediaItemIndex + 1).coerceIn(0, controller.mediaItemCount)
        controller.addMediaItem(insertIndex, mediaItem)
        if (isQueueShuffled && originalUnshuffledItems.isNotEmpty()) {
            originalUnshuffledItems = originalUnshuffledItems + mediaItem
        }
        activeQueueTrackIds = extractMediaItems(controller).mapNotNull { it.mediaId.toLongOrNull() }
        syncStateFromPlayer(controller, refreshQueue = true)
    }

    fun addToQueueEnd(track: Track) {
        val controller = mediaController
        if (controller == null) {
            pendingOnlinePlayRequest = null
            pendingPlayRequest = PendingPlayRequest(
                tracks = listOf(track),
                startIndex = 0,
                queueSourceId = "single_end",
                enableShuffle = false
            )
            return
        }

        if (controller.mediaItemCount == 0) {
            startOrderedQueue(controller, listOf(track), 0, "single_end")
            return
        }

        val mediaItem = track.toMediaItem()
        controller.addMediaItem(mediaItem)
        if (isQueueShuffled && originalUnshuffledItems.isNotEmpty()) {
            originalUnshuffledItems = originalUnshuffledItems + mediaItem
        }
        activeQueueTrackIds = extractMediaItems(controller).mapNotNull { it.mediaId.toLongOrNull() }
        syncStateFromPlayer(controller, refreshQueue = true)
    }

    private fun startOrderedQueue(
        controller: MediaController,
        tracks: List<Track>,
        startIndex: Int,
        queueSourceId: String
    ) {
        hasAttemptedRestore = true
        consecutiveErrorCount = 0
        onlineRefreshJob?.cancel()
        attemptedOnlineRefreshUids.clear()
        controller.shuffleModeEnabled = false
        isQueueShuffled = false
        originalUnshuffledItems = emptyList()
        activeQueueSourceId = queueSourceId
        activeQueueTrackIds = tracks.map { it.id }

        queueLoadJob?.cancel()
        queueLoadJob = viewModelScope.launch {
            val mediaItems = withContext(Dispatchers.Default) {
                tracks.map { it.toMediaItem() }
            }
            applyMediaItemsInBatches(
                controller = controller,
                mediaItems = mediaItems,
                startIndex = startIndex,
                startPositionMs = 0L,
                autoPlay = true
            )
        }
    }

    private fun startOnlineQueue(
        controller: MediaController,
        tracks: List<OnlineTrack>,
        startIndex: Int,
        queueSourceId: String
    ) {
        hasAttemptedRestore = true
        consecutiveErrorCount = 0
        onlineRefreshJob?.cancel()
        attemptedOnlineRefreshUids.clear()
        controller.shuffleModeEnabled = false
        isQueueShuffled = false
        originalUnshuffledItems = emptyList()
        activeQueueSourceId = queueSourceId
        activeQueueTrackIds = tracks.map { -it.id }

        queueLoadJob?.cancel()
        queueLoadJob = viewModelScope.launch {
            val mediaItems = withContext(Dispatchers.Default) {
                tracks.map { it.toMediaItem() }
            }
            applyMediaItemsInBatches(
                controller = controller,
                mediaItems = mediaItems,
                startIndex = startIndex,
                startPositionMs = 0L,
                autoPlay = true
            )
        }
    }

    private fun startShuffledQueue(
        controller: MediaController,
        tracks: List<Track>,
        queueSourceId: String
    ) {
        hasAttemptedRestore = true
        consecutiveErrorCount = 0
        onlineRefreshJob?.cancel()
        attemptedOnlineRefreshUids.clear()
        controller.shuffleModeEnabled = false
        isQueueShuffled = true
        activeQueueSourceId = "${queueSourceId}_shuffled"

        queueLoadJob?.cancel()
        queueLoadJob = viewModelScope.launch {
            val orderedItems = withContext(Dispatchers.Default) {
                tracks.map { it.toMediaItem() }
            }
            val shuffledItems = withContext(Dispatchers.Default) {
                orderedItems.shuffled()
            }
            originalUnshuffledItems = orderedItems
            activeQueueTrackIds = shuffledItems.mapNotNull { it.mediaId.toLongOrNull() }

            applyMediaItemsInBatches(
                controller = controller,
                mediaItems = shuffledItems,
                startIndex = 0,
                startPositionMs = 0L,
                autoPlay = true
            )
        }
    }

    private suspend fun applyMediaItemsInBatches(
        controller: MediaController,
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
        autoPlay: Boolean
    ) {
        if (mediaItems.isEmpty()) return
        val safeStart = startIndex.coerceIn(mediaItems.indices)

        if (mediaItems.size <= QUEUE_BATCH_SIZE) {
            isBatchLoadingQueue = false
            controller.setMediaItems(mediaItems, safeStart, startPositionMs)
            controller.prepare()
            if (autoPlay) controller.play()
            syncStateFromPlayer(controller, refreshQueue = true)
            return
        }

        isBatchLoadingQueue = true
        try {
            val initialEnd = minOf(safeStart + QUEUE_BATCH_SIZE, mediaItems.size)
            val initialBatch = mediaItems.subList(safeStart, initialEnd)
            controller.setMediaItems(initialBatch, 0, startPositionMs)
            controller.prepare()
            if (autoPlay) controller.play()
            syncStateFromPlayer(controller, refreshQueue = false)

            var tailOffset = initialEnd
            while (tailOffset < mediaItems.size && currentCoroutineContext().isActive) {
                yield()
                val nextEnd = minOf(tailOffset + QUEUE_BATCH_SIZE, mediaItems.size)
                controller.addMediaItems(mediaItems.subList(tailOffset, nextEnd))
                tailOffset = nextEnd
            }

            var headOffset = 0
            while (headOffset < safeStart && currentCoroutineContext().isActive) {
                yield()
                val nextEnd = minOf(headOffset + QUEUE_BATCH_SIZE, safeStart)
                controller.addMediaItems(headOffset, mediaItems.subList(headOffset, nextEnd))
                headOffset = nextEnd
            }
        } finally {
            isBatchLoadingQueue = false
            if (mediaController === controller) {
                syncStateFromPlayer(controller, refreshQueue = true)
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) return

        val command = SessionCommand(PlaybackService.CMD_SMOOTH_TOGGLE_PLAY_PAUSE, Bundle.EMPTY)
        if (controller.isSessionCommandAvailable(command)) {
            consecutiveErrorCount = 0
            controller.sendCustomCommand(command, Bundle.EMPTY)
            return
        }

        if (controller.isPlaying) {
            controller.pause()
        } else {
            consecutiveErrorCount = 0
            when (controller.playbackState) {
                Player.STATE_IDLE -> controller.prepare()
                Player.STATE_ENDED -> controller.seekTo(0L)
            }
            controller.play()
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        val controller = mediaController ?: return
        if (minutes <= 0) return
        val args = Bundle().apply {
            putBoolean(PlaybackService.ARG_END_OF_TRACK, false)
            putLong(PlaybackService.ARG_DURATION_MS, minutes * 60_000L)
        }
        controller.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_SET_SLEEP_TIMER, Bundle.EMPTY),
            args
        )
    }

    fun setSleepTimerEndOfTrack() {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putBoolean(PlaybackService.ARG_END_OF_TRACK, true)
        }
        controller.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_SET_SLEEP_TIMER, Bundle.EMPTY),
            args
        )
    }

    fun cancelSleepTimer() {
        val controller = mediaController ?: return
        controller.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_CANCEL_SLEEP_TIMER, Bundle.EMPTY),
            Bundle.EMPTY
        )
    }

    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(AudioSettings.MIN_SPEED, AudioSettings.MAX_SPEED)
        mediaController?.setPlaybackSpeed(safeSpeed)
        viewModelScope.launch {
            preferences.setPlaybackSpeed(safeSpeed)
        }
    }

    fun setSmoothFadeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setSmoothFadeEnabled(enabled)
        }
    }

    fun setGaplessEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setGaplessEnabled(enabled)
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setEqualizerEnabled(enabled)
        }
    }

    fun selectEqualizerPreset(preset: BuiltInEqPreset) {
        viewModelScope.launch {
            preferences.applyEqualizerPreset(preset.id, preset.bandLevelsMb)
        }
    }

    fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) {
        viewModelScope.launch {
            preferences.updateEqualizerBand(bandIndex, levelMb)
        }
    }

    fun resetEqualizer() {
        viewModelScope.launch {
            preferences.resetEqualizer()
        }
    }

    fun openSystemEqualizer(context: Context) {
        val sessionId = _uiState.value.audioSessionId
        val opened = AudioEffectsManager.openSystemEqualizer(context, sessionId)
        if (!opened) {
            _errorEvents.tryEmit(context.getString(R.string.equalizer_system_unavailable))
        }
    }

    fun skipToNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            consecutiveErrorCount = 0
            onlineRefreshJob?.cancel()
            controller.seekToNext()
            if (controller.playbackState == Player.STATE_IDLE) {
                controller.prepare()
            }
            if (!controller.isPlaying) {
                controller.play()
            }
        }
    }

    fun skipToPrevious() {
        val controller = mediaController ?: return
        consecutiveErrorCount = 0
        onlineRefreshJob?.cancel()
        controller.seekToPrevious()
        if (controller.playbackState == Player.STATE_IDLE && controller.mediaItemCount > 0) {
            controller.prepare()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val rawDuration = controller.duration
        val maxDuration = if (rawDuration != C.TIME_UNSET && rawDuration > 0L) {
            rawDuration
        } else {
            _uiState.value.durationMs
        }.coerceAtLeast(0L)

        val clamped = positionMs.coerceIn(0L, maxDuration)
        controller.seekTo(clamped)
        _uiState.update { state ->
            state.copy(
                positionMs = clamped,
                hasPrevious = controller.hasPreviousMediaItem() || clamped > PREVIOUS_THRESHOLD_MS
            )
        }
        persistPlaybackStateNow()
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount <= 1 || isBatchLoadingQueue) return

        controller.shuffleModeEnabled = false

        val currentIndex = controller.currentMediaItemIndex
        if (currentIndex !in 0 until controller.mediaItemCount) return
        val currentItem = controller.getMediaItemAt(currentIndex)
        val currentUid = extractItemUid(currentItem, currentIndex)

        if (!isQueueShuffled) {
            val snapshot = extractMediaItems(controller)
            originalUnshuffledItems = snapshot
            val remaining = snapshot.filterIndexed { idx, _ -> idx != currentIndex }.shuffled()

            queueLoadJob?.cancel()
            queueLoadJob = viewModelScope.launch {
                isBatchLoadingQueue = true
                try {
                    replaceSurroundingItems(
                        controller = controller,
                        currentIndex = currentIndex,
                        beforeItems = emptyList(),
                        afterItems = remaining
                    )
                    isQueueShuffled = true
                    activeQueueTrackIds = listOf(currentItem).plus(remaining)
                        .mapNotNull { it.mediaId.toLongOrNull() }
                } finally {
                    isBatchLoadingQueue = false
                    if (mediaController === controller) {
                        syncStateFromPlayer(controller, refreshQueue = true)
                    }
                }
            }
        } else {
            val baseList = originalUnshuffledItems.ifEmpty { extractMediaItems(controller) }
            val restoreIndex = baseList.indexOfFirst { item ->
                extractItemUid(item, -1) == currentUid
            }.takeIf { it >= 0 }
                ?: baseList.indexOfFirst { it.mediaId == currentItem.mediaId }.takeIf { it >= 0 }
                ?: 0

            val beforeItems = baseList.subList(0, restoreIndex)
            val afterItems = if (restoreIndex + 1 < baseList.size) {
                baseList.subList(restoreIndex + 1, baseList.size)
            } else {
                emptyList()
            }

            queueLoadJob?.cancel()
            queueLoadJob = viewModelScope.launch {
                isBatchLoadingQueue = true
                try {
                    replaceSurroundingItems(
                        controller = controller,
                        currentIndex = currentIndex,
                        beforeItems = beforeItems,
                        afterItems = afterItems
                    )
                    isQueueShuffled = false
                    originalUnshuffledItems = emptyList()
                    activeQueueTrackIds = extractMediaItems(controller)
                        .mapNotNull { it.mediaId.toLongOrNull() }
                } finally {
                    isBatchLoadingQueue = false
                    if (mediaController === controller) {
                        syncStateFromPlayer(controller, refreshQueue = true)
                    }
                }
            }
        }
    }

    private suspend fun replaceSurroundingItems(
        controller: MediaController,
        currentIndex: Int,
        beforeItems: List<MediaItem>,
        afterItems: List<MediaItem>
    ) {
        val count = controller.mediaItemCount
        if (currentIndex + 1 < count) {
            controller.removeMediaItems(currentIndex + 1, count)
        }
        if (currentIndex > 0) {
            controller.removeMediaItems(0, currentIndex)
        }

        var afterOffset = 0
        while (afterOffset < afterItems.size && currentCoroutineContext().isActive) {
            if (afterOffset > 0) yield()
            val end = minOf(afterOffset + QUEUE_BATCH_SIZE, afterItems.size)
            controller.addMediaItems(afterItems.subList(afterOffset, end))
            afterOffset = end
        }

        var beforeOffset = 0
        while (beforeOffset < beforeItems.size && currentCoroutineContext().isActive) {
            if (beforeOffset > 0) yield()
            val end = minOf(beforeOffset + QUEUE_BATCH_SIZE, beforeItems.size)
            controller.addMediaItems(beforeOffset, beforeItems.subList(beforeOffset, end))
            beforeOffset = end
        }
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun refreshQueue() {
        val controller = mediaController ?: return
        syncStateFromPlayer(controller, refreshQueue = true)
    }

    fun playQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index !in 0 until controller.mediaItemCount) return
        consecutiveErrorCount = 0
        onlineRefreshJob?.cancel()
        if (index == controller.currentMediaItemIndex) {
            if (controller.playbackState == Player.STATE_IDLE) {
                controller.prepare()
            }
            if (!controller.isPlaying) {
                controller.play()
            }
            return
        }
        controller.seekToDefaultPosition(index)
        if (controller.playbackState == Player.STATE_IDLE) {
            controller.prepare()
        }
        controller.play()
        syncStateFromPlayer(controller, refreshQueue = false)
    }

    fun removeFromQueue(index: Int): RemovedQueueEntry? {
        val controller = mediaController ?: return null
        if (index !in 0 until controller.mediaItemCount) return null

        val item = controller.getMediaItemAt(index)
        val uid = extractItemUid(item, index)
        val title = item.mediaMetadata.title?.toString().orEmpty().ifEmpty { "Без названия" }

        controller.removeMediaItem(index)
        if (originalUnshuffledItems.isNotEmpty()) {
            originalUnshuffledItems = originalUnshuffledItems.filterNot { existing ->
                extractItemUid(existing, -1) == uid
            }
        }
        activeQueueTrackIds = extractMediaItems(controller).mapNotNull { it.mediaId.toLongOrNull() }
        syncStateFromPlayer(controller, refreshQueue = true)

        return RemovedQueueEntry(
            index = index,
            mediaItem = item,
            title = title,
            uid = uid
        )
    }

    fun restoreToQueue(entry: RemovedQueueEntry) {
        val controller = mediaController ?: return
        val insertIndex = entry.index.coerceIn(0, controller.mediaItemCount)
        controller.addMediaItem(insertIndex, entry.mediaItem)
        if (isQueueShuffled && originalUnshuffledItems.isNotEmpty()) {
            val origIndex = entry.index.coerceIn(0, originalUnshuffledItems.size)
            originalUnshuffledItems = originalUnshuffledItems.toMutableList().apply {
                add(origIndex, entry.mediaItem)
            }
        }
        activeQueueTrackIds = extractMediaItems(controller).mapNotNull { it.mediaId.toLongOrNull() }
        syncStateFromPlayer(controller, refreshQueue = true)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val controller = mediaController ?: return
        val count = controller.mediaItemCount
        if (fromIndex !in 0 until count || toIndex !in 0 until count || fromIndex == toIndex) return
        controller.moveMediaItem(fromIndex, toIndex)
        activeQueueTrackIds = extractMediaItems(controller).mapNotNull { it.mediaId.toLongOrNull() }
        syncStateFromPlayer(controller, refreshQueue = true)
    }

    private fun refreshDynamicAccent(trackUri: Uri?, force: Boolean) {
        if (!dynamicColorsEnabled || trackUri == null) {
            accentExtractJob?.cancel()
            lastAccentTrackUri = null
            _uiState.update { it.copy(dynamicAccentColor = null) }
            return
        }

        if (!force && trackUri == lastAccentTrackUri) return
        lastAccentTrackUri = trackUri

        accentExtractJob?.cancel()
        accentExtractJob = viewModelScope.launch {
            val extracted = runCatching {
                ArtworkColorExtractor.extractAccentColor(getApplication(), trackUri)
            }.getOrNull()

            val state = _uiState.value
            val currentSourceUri = if (state.isCurrentTrackOnline) {
                state.currentArtworkUri
            } else {
                state.currentTrackUri
            }
            if (dynamicColorsEnabled && currentSourceUri == trackUri) {
                _uiState.update { it.copy(dynamicAccentColor = extracted) }
            }
        }
    }

    private fun schedulePlayRecordIfNeeded(player: Player) {
        if (!player.isPlaying) return
        val item = player.currentMediaItem ?: return
        val extras = item.mediaMetadata.extras
        if (extras?.getBoolean(EXTRA_IS_ONLINE, false) == true) return
        val stableKey = extras?.getString(EXTRA_STABLE_KEY)
            ?.takeIf { it.isNotBlank() }
            ?: return
        val uid = extractItemUid(item, player.currentMediaItemIndex)

        if (uid == lastRecordedPlayUid) return
        if (playRecordJob?.isActive == true && pendingRecordUid == uid) return

        val rawDur = player.duration
        val delayMs = if (rawDur != C.TIME_UNSET && rawDur > 0L) {
            minOf(PLAY_RECORD_DELAY_MS, (rawDur / 2L).coerceAtLeast(800L))
        } else {
            PLAY_RECORD_DELAY_MS
        }

        playRecordJob?.cancel()
        pendingRecordUid = uid
        playRecordJob = viewModelScope.launch {
            delay(delayMs)
            val currentPlayer = mediaController ?: return@launch
            val currentItem = currentPlayer.currentMediaItem ?: return@launch
            if (currentItem.mediaMetadata.extras?.getBoolean(EXTRA_IS_ONLINE, false) == true) {
                return@launch
            }
            val currentUid = extractItemUid(currentItem, currentPlayer.currentMediaItemIndex)
            if (currentPlayer.isPlaying && currentUid == uid) {
                lastRecordedPlayUid = uid
                pendingRecordUid = -1L
                preferences.recordTrackPlay(stableKey)
            }
        }
    }

    private fun persistPlaybackStateNow() {
        val controller = mediaController ?: return
        val item = controller.currentMediaItem ?: return
        val extras = item.mediaMetadata.extras
        if (extras?.getBoolean(EXTRA_IS_ONLINE, false) == true) return
        val key = extras?.getString(EXTRA_STABLE_KEY) ?: return
        val pos = controller.currentPosition.coerceAtLeast(0L)
        val repeat = controller.repeatMode
        val sourceId = activeQueueSourceId
        lastPersistElapsedMs = SystemClock.elapsedRealtime()

        viewModelScope.launch {
            preferences.savePlaybackSnapshot(
                trackKey = key,
                positionMs = pos,
                queueSourceId = sourceId,
                repeatMode = repeat
            )
        }
    }

    private fun handlePlaybackError(error: PlaybackException) {
        val controller = mediaController ?: return
        val currentIndex = controller.currentMediaItemIndex
        val currentItem = controller.currentMediaItem
        val extras = currentItem?.mediaMetadata?.extras
        val isOnline = extras?.getBoolean(EXTRA_IS_ONLINE, false) == true
        val currentTitle = currentItem?.mediaMetadata?.title
            ?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: _uiState.value.currentTitle.ifBlank { "Трек" }

        if (isOnline && currentItem != null && currentIndex in 0 until controller.mediaItemCount) {
            val uid = extractItemUid(currentItem, currentIndex)
            val isAudioHardwareError = error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED

            if (!isAudioHardwareError && attemptedOnlineRefreshUids.add(uid)) {
                tryRefreshExpiredOnlineItem(
                    controller = controller,
                    failedItem = currentItem,
                    failedIndex = currentIndex,
                    failedUid = uid,
                    fallbackReason = mapErrorReason(error, true)
                )
                return
            }

            val reason = mapErrorReason(error, true)
            skipOrReportOnlineError(controller, currentTitle, reason)
            return
        }

        val reason = mapErrorReason(error, false)
        consecutiveErrorCount += 1

        val maxSkips = minOf(MAX_CONSECUTIVE_ERRORS, (controller.mediaItemCount - 1).coerceAtLeast(0))
        val hasDistinctNext = controller.mediaItemCount > 1 && hasDistinctNextTrack(controller)
        val canAutoSkip = consecutiveErrorCount <= maxSkips && hasDistinctNext

        if (canAutoSkip) {
            _errorEvents.tryEmit("Пропущен «$currentTitle»: $reason")
            controller.seekToNext()
            controller.prepare()
            controller.play()
        } else {
            val message = if (consecutiveErrorCount > MAX_CONSECUTIVE_ERRORS) {
                "Воспроизведение остановлено: слишком много повреждённых файлов подряд"
            } else {
                "Не удалось воспроизвести «$currentTitle»: $reason"
            }
            consecutiveErrorCount = 0
            _errorEvents.tryEmit(message)
        }
    }

    private fun tryRefreshExpiredOnlineItem(
        controller: MediaController,
        failedItem: MediaItem,
        failedIndex: Int,
        failedUid: Long,
        fallbackReason: String
    ) {
        val metadata = failedItem.mediaMetadata
        val extras = metadata.extras
        val title = metadata.title?.toString().orEmpty().trim()
        val artist = metadata.artist?.toString().orEmpty().trim()
        val oldTrackId = failedItem.mediaId.toLongOrNull()?.let { abs(it) } ?: 0L
        val oldDurationMs = extras?.getLong(EXTRA_DURATION_MS, 0L) ?: 0L
        val oldStableKey = extras?.getString(EXTRA_STABLE_KEY).orEmpty()
        val oldAlbum = metadata.albumTitle?.toString().orEmpty().ifBlank { "Избранное" }

        onlineRefreshJob?.cancel()
        onlineRefreshJob = viewModelScope.launch {
            val searchQuery = buildString {
                if (artist.isNotEmpty() && !artist.equals("Неизвестный исполнитель", ignoreCase = true)) {
                    append(artist)
                    append(' ')
                }
                append(title)
            }.trim()

            val freshTrack = if (searchQuery.length >= 2) {
                val baseUrl = runCatching { preferences.readHitmosBaseUrl() }
                    .getOrDefault(PreferencesRepository.DEFAULT_HITMOS_BASE_URL)
                when (val result = onlineAggregator.searchTracks(searchQuery, baseUrl)) {
                    is OnlineAggregatedSearchResult.Success -> {
                        pickBestRefreshedOnlineTrack(
                            candidates = result.tracks,
                            oldTrackId = oldTrackId,
                            artist = artist,
                            title = title,
                            oldDurationMs = oldDurationMs
                        )
                    }
                    is OnlineAggregatedSearchResult.Error -> null
                }
            } else {
                null
            }

            if (mediaController !== controller) return@launch
            if (controller.currentMediaItemIndex != failedIndex) return@launch
            val liveItem = controller.currentMediaItem ?: return@launch
            if (extractItemUid(liveItem, failedIndex) != failedUid) return@launch

            if (freshTrack != null) {
                if (oldTrackId > 0L) {
                    preferences.updateFavoriteOnlineTrackStream(oldTrackId, freshTrack)
                }

                val updatedItem = buildRefreshedOnlineMediaItem(
                    preservedUid = failedUid,
                    preservedMediaId = failedItem.mediaId,
                    preservedStableKey = oldStableKey.ifBlank { freshTrack.stableKey },
                    preservedAlbum = oldAlbum,
                    freshTrack = freshTrack
                )

                controller.replaceMediaItem(failedIndex, updatedItem)
                if (originalUnshuffledItems.isNotEmpty()) {
                    originalUnshuffledItems = originalUnshuffledItems.map { existing ->
                        if (extractItemUid(existing, -1) == failedUid) updatedItem else existing
                    }
                }
                controller.seekTo(failedIndex, 0L)
                controller.prepare()
                controller.play()
                syncStateFromPlayer(controller, refreshQueue = true)
            } else {
                skipOrReportOnlineError(
                    controller = controller,
                    trackTitle = title.ifBlank { "Трек" },
                    reason = fallbackReason
                )
            }
        }
    }

    private fun pickBestRefreshedOnlineTrack(
        candidates: List<OnlineTrack>,
        oldTrackId: Long,
        artist: String,
        title: String,
        oldDurationMs: Long
    ): OnlineTrack? {
        if (candidates.isEmpty()) return null
        if (oldTrackId > 0L) {
            candidates.firstOrNull { it.id == oldTrackId }?.let { return it }
        }

        val targetKey = normalizeTrackMatchKey(artist, title)
        val exactMatches = if (targetKey.isNotEmpty()) {
            candidates.filter { normalizeTrackMatchKey(it.artist, it.title) == targetKey }
        } else {
            emptyList()
        }

        val pool = exactMatches.ifEmpty {
            val cleanTitle = normalizeTrackMatchKey("", title)
            candidates.filter { normalizeTrackMatchKey("", it.title) == cleanTitle }
        }.ifEmpty {
            return candidates.firstOrNull()
        }

        if (oldDurationMs > 0L) {
            return pool.minByOrNull { abs(it.durationMs - oldDurationMs) }
        }
        return pool.firstOrNull { !it.imageUrl.isNullOrBlank() } ?: pool.firstOrNull()
    }

    private fun buildRefreshedOnlineMediaItem(
        preservedUid: Long,
        preservedMediaId: String,
        preservedStableKey: String,
        preservedAlbum: String,
        freshTrack: OnlineTrack
    ): MediaItem {
        val streamUri = Uri.parse(freshTrack.playUrl)
        val artUri = freshTrack.imageUrl?.takeIf { it.isNotBlank() }?.let {
            runCatching { Uri.parse(it) }.getOrNull()
        }
        val extras = Bundle().apply {
            putLong(EXTRA_QUEUE_UID, preservedUid)
            putString(EXTRA_STABLE_KEY, preservedStableKey)
            putBoolean(EXTRA_IS_ONLINE, true)
            putLong(EXTRA_ALBUM_ID, 0L)
            putString(EXTRA_CONTENT_URI, freshTrack.playUrl)
            putString(EXTRA_DOWNLOAD_URL, freshTrack.downloadUrl)
            putString(EXTRA_ONLINE_SOURCE, freshTrack.source.name)
            if (freshTrack.imageUrl != null) {
                putString(EXTRA_ARTWORK_URL, freshTrack.imageUrl)
            }
            putLong(EXTRA_DURATION_MS, freshTrack.durationMs)
            putString(EXTRA_FOLDER_PATH, "")
            putLong(EXTRA_SIZE_BYTES, 0L)
        }

        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(freshTrack.title)
            .setArtist(freshTrack.artist)
            .setAlbumTitle(preservedAlbum)
            .setExtras(extras)
        if (artUri != null) {
            metadataBuilder.setArtworkUri(artUri)
        }

        return MediaItem.Builder()
            .setMediaId(preservedMediaId)
            .setUri(streamUri)
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    private fun skipOrReportOnlineError(
        controller: MediaController,
        trackTitle: String,
        reason: String
    ) {
        consecutiveErrorCount += 1
        val maxSkips = minOf(MAX_CONSECUTIVE_ERRORS, (controller.mediaItemCount - 1).coerceAtLeast(0))
        val hasDistinctNext = controller.mediaItemCount > 1 && hasDistinctNextTrack(controller)
        val canAutoSkip = consecutiveErrorCount <= maxSkips && hasDistinctNext

        if (canAutoSkip) {
            _errorEvents.tryEmit("Пропущен «$trackTitle»: $reason")
            controller.seekToNext()
            controller.prepare()
            controller.play()
        } else {
            val message = if (consecutiveErrorCount > MAX_CONSECUTIVE_ERRORS) {
                "Воспроизведение остановлено: проверьте подключение к интернету"
            } else {
                "Не удалось воспроизвести «$trackTitle»: $reason"
            }
            consecutiveErrorCount = 0
            _errorEvents.tryEmit(message)
        }
    }

    private fun hasDistinctNextTrack(controller: MediaController): Boolean {
        if (!controller.hasNextMediaItem()) return false
        if (controller.repeatMode == Player.REPEAT_MODE_ONE) {
            return controller.currentMediaItemIndex < controller.mediaItemCount - 1
        }
        return true
    }

    private fun mapErrorReason(error: PlaybackException, isOnline: Boolean): String {
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "проверьте подключение к интернету"

            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "поток временно недоступен"

            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> {
                if (isOnline) "поток недоступен" else "файл недоступен или удалён"
            }

            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> "формат не поддерживается или файл повреждён"

            PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED -> "ошибка аудиовыхода"

            else -> if (isOnline) "ошибка загрузки потока" else "ошибка чтения аудио"
        }
    }

    private fun allowPlayTrigger(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlayTriggerElapsedMs < PLAY_DEBOUNCE_MS) {
            return false
        }
        lastPlayTriggerElapsedMs = now
        return true
    }

    private fun syncStateFromPlayer(player: Player, refreshQueue: Boolean) {
        val item = player.currentMediaItem
        val metadata = item?.mediaMetadata
        val extras = metadata?.extras

        val trackId = item?.mediaId?.toLongOrNull()
        val stableKey = extras?.getString(EXTRA_STABLE_KEY)
        val isOnline = extras?.getBoolean(EXTRA_IS_ONLINE, false) ?: false
        val onlineTrackId = if (isOnline && trackId != null) {
            abs(trackId)
        } else {
            null
        }
        val uriString = extras?.getString(EXTRA_CONTENT_URI)
        val trackUri = uriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val artworkUrlString = extras?.getString(EXTRA_ARTWORK_URL)
        val artworkUri = artworkUrlString?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val downloadUrlString = extras?.getString(EXTRA_DOWNLOAD_URL)
        val onlineSource = OnlineTrackSource.fromName(extras?.getString(EXTRA_ONLINE_SOURCE))
        val albumId = extras?.getLong(EXTRA_ALBUM_ID, 0L) ?: 0L
        val fallbackDuration = extras?.getLong(EXTRA_DURATION_MS, 0L) ?: 0L
        val folderPath = extras?.getString(EXTRA_FOLDER_PATH).orEmpty()
        val sizeBytes = extras?.getLong(EXTRA_SIZE_BYTES, 0L) ?: 0L

        val rawDuration = player.duration
        val durationMs = if (rawDuration != C.TIME_UNSET && rawDuration > 0L) {
            rawDuration
        } else {
            fallbackDuration
        }

        val currentTitle = metadata?.title?.toString().orEmpty()
        val currentArtist = metadata?.artist?.toString().orEmpty()

        val currentOnlineTrack = if (isOnline && onlineTrackId != null && !uriString.isNullOrBlank()) {
            OnlineTrack(
                id = onlineTrackId,
                title = currentTitle.ifBlank { "Без названия" },
                artist = currentArtist.ifBlank { "Неизвестный исполнитель" },
                durationSec = (durationMs / 1000L).coerceAtLeast(0L),
                playUrl = uriString,
                downloadUrl = downloadUrlString?.takeIf { it.isNotBlank() } ?: uriString,
                imageUrl = artworkUrlString?.takeIf { it.isNotBlank() },
                source = onlineSource
            )
        } else {
            null
        }

        val isPlaying = player.isPlaying
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        val queue = if (refreshQueue) extractQueue(player) else _uiState.value.queue

        _uiState.update { prev ->
            prev.copy(
                isConnected = true,
                currentTrackId = trackId,
                currentTrackKey = stableKey,
                currentOnlineTrackId = onlineTrackId,
                currentOnlineTrack = currentOnlineTrack,
                isCurrentTrackOnline = isOnline,
                currentTitle = currentTitle,
                currentArtist = currentArtist,
                currentAlbum = metadata?.albumTitle?.toString().orEmpty(),
                currentAlbumId = albumId,
                currentTrackUri = trackUri,
                currentArtworkUri = artworkUri,
                currentFolderPath = folderPath,
                currentSizeBytes = sizeBytes,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                hasPrevious = player.hasPreviousMediaItem() || positionMs > PREVIOUS_THRESHOLD_MS,
                hasNext = player.hasNextMediaItem(),
                shuffleEnabled = isQueueShuffled,
                repeatMode = player.repeatMode,
                currentIndex = player.currentMediaItemIndex,
                queueSize = player.mediaItemCount,
                queue = queue
            )
        }

        val accentSourceUri = if (isOnline) artworkUri else trackUri
        refreshDynamicAccent(trackUri = accentSourceUri, force = false)
        if (isPlaying) {
            schedulePlayRecordIfNeeded(player)
        }
        updateProgressTicker(isPlaying)
    }

    private fun extractMediaItems(player: Player): List<MediaItem> {
        val count = player.mediaItemCount
        if (count == 0) return emptyList()
        return List(count) { index -> player.getMediaItemAt(index) }
    }

    private fun extractQueue(player: Player): List<QueueItem> {
        val count = player.mediaItemCount
        if (count == 0) return emptyList()
        return List(count) { index ->
            val item = player.getMediaItemAt(index)
            val metadata = item.mediaMetadata
            val extras = metadata.extras
            val isOnline = extras?.getBoolean(EXTRA_IS_ONLINE, false) ?: false
            val uriString = extras?.getString(EXTRA_CONTENT_URI)
            val artworkString = extras?.getString(EXTRA_ARTWORK_URL)
            QueueItem(
                uid = extractItemUid(item, index),
                index = index,
                trackId = item.mediaId.toLongOrNull() ?: index.toLong(),
                stableKey = extras?.getString(EXTRA_STABLE_KEY).orEmpty(),
                title = metadata.title?.toString().orEmpty().ifEmpty { "Без названия" },
                artist = metadata.artist?.toString().orEmpty().ifEmpty { "Неизвестный исполнитель" },
                albumId = extras?.getLong(EXTRA_ALBUM_ID, 0L) ?: 0L,
                trackUri = uriString?.let { runCatching { Uri.parse(it) }.getOrNull() },
                artworkUri = artworkString?.let { runCatching { Uri.parse(it) }.getOrNull() },
                isOnline = isOnline,
                durationMs = extras?.getLong(EXTRA_DURATION_MS, 0L) ?: 0L
            )
        }
    }

    private fun extractItemUid(item: MediaItem, fallbackIndex: Int): Long {
        val storedUid = item.mediaMetadata.extras?.getLong(EXTRA_QUEUE_UID, -1L) ?: -1L
        if (storedUid > 0L) return storedUid
        val mediaLong = item.mediaId.toLongOrNull() ?: fallbackIndex.toLong()
        return (mediaLong * 31L) + fallbackIndex.toLong() + 1_000_000L
    }

    private fun updateProgressTicker(isPlaying: Boolean) {
        if (isPlaying) {
            if (progressTickerJob?.isActive == true) return
            progressTickerJob = viewModelScope.launch {
                while (isActive) {
                    val controller = mediaController
                    if (controller != null) {
                        val pos = controller.currentPosition.coerceAtLeast(0L)
                        val rawDur = controller.duration
                        _uiState.update { state ->
                            val dur = if (rawDur != C.TIME_UNSET && rawDur > 0L) rawDur else state.durationMs
                            state.copy(
                                positionMs = pos,
                                durationMs = dur,
                                hasPrevious = controller.hasPreviousMediaItem() || pos > PREVIOUS_THRESHOLD_MS
                            )
                        }
                        if (SystemClock.elapsedRealtime() - lastPersistElapsedMs >= PERIODIC_PERSIST_MS) {
                            persistPlaybackStateNow()
                        }
                    }
                    delay(400L)
                }
            }
        } else {
            progressTickerJob?.cancel()
            progressTickerJob = null
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val uid = uidGenerator.getAndIncrement()
        if (isOnline) {
            val playStr = contentUri.toString()
            val artUri = artworkUrl?.takeIf { it.isNotBlank() }?.let {
                runCatching { Uri.parse(it) }.getOrNull()
            }
            val extras = Bundle().apply {
                putLong(EXTRA_QUEUE_UID, uid)
                putString(EXTRA_STABLE_KEY, stableKey)
                putBoolean(EXTRA_IS_ONLINE, true)
                putLong(EXTRA_ALBUM_ID, 0L)
                putString(EXTRA_CONTENT_URI, playStr)
                putString(EXTRA_DOWNLOAD_URL, downloadUrl?.takeIf { it.isNotBlank() } ?: playStr)
                putString(EXTRA_ONLINE_SOURCE, (onlineSource ?: OnlineTrackSource.HITMOS).name)
                if (!artworkUrl.isNullOrBlank()) {
                    putString(EXTRA_ARTWORK_URL, artworkUrl)
                }
                putLong(EXTRA_DURATION_MS, durationMs)
                putString(EXTRA_FOLDER_PATH, "")
                putLong(EXTRA_SIZE_BYTES, 0L)
            }

            val metadataBuilder = MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album.ifBlank { "Избранное" })
                .setExtras(extras)
            if (artUri != null) {
                metadataBuilder.setArtworkUri(artUri)
            }

            return MediaItem.Builder()
                .setMediaId(id.toString())
                .setUri(contentUri)
                .setMediaMetadata(metadataBuilder.build())
                .build()
        }

        val extras = Bundle().apply {
            putLong(EXTRA_QUEUE_UID, uid)
            putString(EXTRA_STABLE_KEY, stableKey)
            putBoolean(EXTRA_IS_ONLINE, false)
            putLong(EXTRA_ALBUM_ID, albumId)
            putString(EXTRA_CONTENT_URI, contentUri.toString())
            putLong(EXTRA_DURATION_MS, durationMs)
            putString(EXTRA_FOLDER_PATH, folderPath)
            putLong(EXTRA_SIZE_BYTES, sizeBytes)
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(contentUri)
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun OnlineTrack.toMediaItem(): MediaItem {
        val uid = uidGenerator.getAndIncrement()
        val streamUri = Uri.parse(playUrl)
        val artUri = imageUrl?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val extras = Bundle().apply {
            putLong(EXTRA_QUEUE_UID, uid)
            putString(EXTRA_STABLE_KEY, stableKey)
            putBoolean(EXTRA_IS_ONLINE, true)
            putLong(EXTRA_ALBUM_ID, 0L)
            putString(EXTRA_CONTENT_URI, playUrl)
            putString(EXTRA_DOWNLOAD_URL, downloadUrl)
            putString(EXTRA_ONLINE_SOURCE, source.name)
            if (imageUrl != null) {
                putString(EXTRA_ARTWORK_URL, imageUrl)
            }
            putLong(EXTRA_DURATION_MS, durationMs)
            putString(EXTRA_FOLDER_PATH, "")
            putLong(EXTRA_SIZE_BYTES, 0L)
        }

        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle("Предпрослушивание")
            .setExtras(extras)
        if (artUri != null) {
            metadataBuilder.setArtworkUri(artUri)
        }

        return MediaItem.Builder()
            .setMediaId((-id).toString())
            .setUri(streamUri)
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    override fun onCleared() {
        persistPlaybackStateNow()
        queueLoadJob?.cancel()
        progressTickerJob?.cancel()
        accentExtractJob?.cancel()
        playRecordJob?.cancel()
        onlineRefreshJob?.cancel()
        mediaController?.removeListener(playerListener)
        mediaController = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onCleared()
    }

    companion object {
        private const val EXTRA_QUEUE_UID = "sideb_queue_uid"
        private const val EXTRA_STABLE_KEY = "sideb_stable_key"
        private const val EXTRA_IS_ONLINE = "sideb_is_online"
        private const val EXTRA_ALBUM_ID = "sideb_album_id"
        private const val EXTRA_CONTENT_URI = "sideb_content_uri"
        private const val EXTRA_ARTWORK_URL = "sideb_artwork_url"
        private const val EXTRA_DOWNLOAD_URL = "sideb_download_url"
        private const val EXTRA_ONLINE_SOURCE = "sideb_online_source"
        private const val EXTRA_DURATION_MS = "sideb_duration_ms"
        private const val EXTRA_FOLDER_PATH = "sideb_folder_path"
        private const val EXTRA_SIZE_BYTES = "sideb_size_bytes"
        private const val QUEUE_BATCH_SIZE = 200
        private const val PLAY_DEBOUNCE_MS = 280L
        private const val PERIODIC_PERSIST_MS = 10_000L
        private const val PLAY_RECORD_DELAY_MS = 3_000L
        private const val MAX_CONSECUTIVE_ERRORS = 3
        private const val PREVIOUS_THRESHOLD_MS = 3_000L
    }
}
