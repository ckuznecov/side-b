package app.sideb.player.player

import android.app.Application
import android.content.ComponentName
import android.content.ContentUris
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.sideb.player.data.Track
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class QueueItem(
    val index: Int,
    val trackId: Long,
    val title: String,
    val artist: String,
    val albumId: Long,
    val trackUri: Uri?,
    val durationMs: Long
)

data class PlaybackUiState(
    val isConnected: Boolean = false,
    val currentTrackId: Long? = null,
    val currentTitle: String = "",
    val currentArtist: String = "",
    val currentAlbum: String = "",
    val currentAlbumId: Long = 0L,
    val currentTrackUri: Uri? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val currentIndex: Int = -1,
    val queueSize: Int = 0,
    val queue: List<QueueItem> = emptyList()
) {
    val hasActiveTrack: Boolean
        get() = currentTrackId != null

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
    val enableShuffle: Boolean
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressTickerJob: Job? = null
    private var pendingPlayRequest: PendingPlayRequest? = null

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val shouldRefreshQueue = events.containsAny(
                Player.EVENT_TIMELINE_CHANGED,
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_MEDIA_METADATA_CHANGED
            ) || _uiState.value.queue.size != player.mediaItemCount

            syncStateFromPlayer(player, refreshQueue = shouldRefreshQueue)
        }
    }

    init {
        connectToPlaybackService()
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
                controller.addListener(playerListener)
                syncStateFromPlayer(controller, refreshQueue = true)

                val pending = pendingPlayRequest
                if (pending != null) {
                    pendingPlayRequest = null
                    if (pending.enableShuffle) {
                        controller.shuffleModeEnabled = true
                    }
                    startQueue(controller, pending.tracks, pending.startIndex)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun playTracks(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(tracks.indices)
        val controller = mediaController

        if (controller == null) {
            pendingPlayRequest = PendingPlayRequest(tracks, safeIndex, enableShuffle = false)
            return
        }

        val targetTrack = tracks[safeIndex]
        if (_uiState.value.currentTrackId == targetTrack.id && controller.mediaItemCount > 0) {
            togglePlayPause()
            return
        }

        startQueue(controller, tracks, safeIndex)
    }

    fun playShuffled(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val startIndex = tracks.indices.random()
        val controller = mediaController

        if (controller == null) {
            pendingPlayRequest = PendingPlayRequest(tracks, startIndex, enableShuffle = true)
            return
        }

        controller.shuffleModeEnabled = true
        startQueue(controller, tracks, startIndex)
    }

    private fun startQueue(controller: MediaController, tracks: List<Track>, startIndex: Int) {
        val mediaItems = tracks.map { it.toMediaItem() }
        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        controller.play()
        syncStateFromPlayer(controller, refreshQueue = true)
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_ENDED && controller.mediaItemCount > 0) {
                controller.seekTo(0L)
            }
            controller.play()
        }
    }

    fun skipToNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNext()
            if (!controller.isPlaying) {
                controller.play()
            }
        }
    }

    fun skipToPrevious() {
        val controller = mediaController ?: return
        controller.seekToPrevious()
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        controller.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun playQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index !in 0 until controller.mediaItemCount) return
        if (index == controller.currentMediaItemIndex) {
            if (!controller.isPlaying) {
                controller.play()
            }
            return
        }
        controller.seekToDefaultPosition(index)
        controller.play()
        syncStateFromPlayer(controller, refreshQueue = false)
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index !in 0 until controller.mediaItemCount) return
        controller.removeMediaItem(index)
        syncStateFromPlayer(controller, refreshQueue = true)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val controller = mediaController ?: return
        val count = controller.mediaItemCount
        if (fromIndex !in 0 until count || toIndex !in 0 until count || fromIndex == toIndex) return
        controller.moveMediaItem(fromIndex, toIndex)
        syncStateFromPlayer(controller, refreshQueue = true)
    }

    private fun syncStateFromPlayer(player: Player, refreshQueue: Boolean) {
        val item = player.currentMediaItem
        val metadata = item?.mediaMetadata
        val extras = metadata?.extras

        val trackId = item?.mediaId?.toLongOrNull()
        val uriString = extras?.getString(EXTRA_CONTENT_URI)
        val trackUri = uriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val albumId = extras?.getLong(EXTRA_ALBUM_ID, 0L) ?: 0L
        val fallbackDuration = extras?.getLong(EXTRA_DURATION_MS, 0L) ?: 0L

        val rawDuration = player.duration
        val durationMs = if (rawDuration != C.TIME_UNSET && rawDuration > 0L) {
            rawDuration
        } else {
            fallbackDuration
        }

        val isPlaying = player.isPlaying
        val queue = if (refreshQueue) extractQueue(player) else _uiState.value.queue

        _uiState.value = PlaybackUiState(
            isConnected = true,
            currentTrackId = trackId,
            currentTitle = metadata?.title?.toString().orEmpty(),
            currentArtist = metadata?.artist?.toString().orEmpty(),
            currentAlbum = metadata?.albumTitle?.toString().orEmpty(),
            currentAlbumId = albumId,
            currentTrackUri = trackUri,
            isPlaying = isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = durationMs,
            hasPrevious = player.hasPreviousMediaItem() || player.currentPosition > 3_000L,
            hasNext = player.hasNextMediaItem(),
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            currentIndex = player.currentMediaItemIndex,
            queueSize = player.mediaItemCount,
            queue = queue
        )

        updateProgressTicker(isPlaying)
    }

    private fun extractQueue(player: Player): List<QueueItem> {
        val count = player.mediaItemCount
        if (count == 0) return emptyList()
        return List(count) { index ->
            val item = player.getMediaItemAt(index)
            val metadata = item.mediaMetadata
            val extras = metadata.extras
            val uriString = extras?.getString(EXTRA_CONTENT_URI)
            QueueItem(
                index = index,
                trackId = item.mediaId.toLongOrNull() ?: index.toLong(),
                title = metadata.title?.toString().orEmpty().ifEmpty { "Без названия" },
                artist = metadata.artist?.toString().orEmpty().ifEmpty { "Неизвестный исполнитель" },
                albumId = extras?.getLong(EXTRA_ALBUM_ID, 0L) ?: 0L,
                trackUri = uriString?.let { runCatching { Uri.parse(it) }.getOrNull() },
                durationMs = extras?.getLong(EXTRA_DURATION_MS, 0L) ?: 0L
            )
        }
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
                                hasPrevious = controller.hasPreviousMediaItem() || pos > 3_000L
                            )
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
        val extras = Bundle().apply {
            putLong(EXTRA_ALBUM_ID, albumId)
            putString(EXTRA_CONTENT_URI, contentUri.toString())
            putLong(EXTRA_DURATION_MS, durationMs)
        }

        val albumArtUri = if (albumId > 0L) {
            ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"),
                albumId
            )
        } else {
            null
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri)
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }

    override fun onCleared() {
        progressTickerJob?.cancel()
        mediaController?.removeListener(playerListener)
        mediaController = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onCleared()
    }

    companion object {
        private const val EXTRA_ALBUM_ID = "sideb_album_id"
        private const val EXTRA_CONTENT_URI = "sideb_content_uri"
        private const val EXTRA_DURATION_MS = "sideb_duration_ms"
    }
}
