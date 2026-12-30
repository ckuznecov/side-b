package app.sideb.player.ui.nowplaying

import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import app.sideb.player.R
import app.sideb.player.data.TrackArtwork
import app.sideb.player.data.formatDuration
import app.sideb.player.player.PlaybackRuntimeBridge
import app.sideb.player.player.PlaybackUiState
import app.sideb.player.player.RemovedQueueEntry
import app.sideb.player.player.SleepTimerMode
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.components.TrackDetailsInfo
import app.sideb.player.ui.components.TrackDetailsSheet
import app.sideb.player.ui.components.shareAudioTrack
import app.sideb.player.ui.library.OnlineDownloadState
import app.sideb.player.ui.theme.LocalSideBColors
import app.sideb.player.ui.theme.SideBColors
import coil.ImageLoader
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    isFavorite: Boolean,
    onlineDownloadState: OnlineDownloadState? = null,
    onDownloadCurrentOnlineTrack: (() -> Unit)? = null,
    imageLoader: ImageLoader,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onRefreshQueue: () -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> RemovedQueueEntry?,
    onRestoreQueueItem: (RemovedQueueEntry) -> Unit,
    onSetSleepTimerMinutes: (Int) -> Unit,
    onSetSleepTimerEndOfTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onOpenEqualizer: () -> Unit = {},
    onNavigateToFolder: (String) -> Unit,
    onDismiss: () -> Unit,
    onDismissBySwipe: () -> Unit
) {
    val basePalette = LocalSideBColors.current
    val hasDynamicAccent = playbackState.dynamicAccentColor != null
    val targetAccent = playbackState.dynamicAccentColor ?: SideBColors.DefaultAccent
    val animatedAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 480),
        label = "now_playing_dynamic_accent"
    )
    val dynamicPalette = remember(basePalette, animatedAccent) {
        basePalette.withAccent(animatedAccent)
    }

    CompositionLocalProvider(LocalSideBColors provides dynamicPalette) {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val haptic = LocalHapticFeedback.current
        val density = LocalDensity.current
        val scope = rememberCoroutineScope()

        val dismissDistancePx = with(density) { 100.dp.toPx() }
        val dismissVelocityPx = with(density) { 800.dp.toPx() }
        val minDragForFlingPx = with(density) { 24.dp.toPx() }

        val latestOnDismissBySwipe by rememberUpdatedState(onDismissBySwipe)

        val dragOffsetY = remember { Animatable(0f) }
        var containerHeightPx by remember { mutableFloatStateOf(0f) }
        var isDismissingBySwipe by remember { mutableStateOf(false) }

        var showQueueSheet by rememberSaveable { mutableStateOf(false) }
        var showTrackDetails by rememberSaveable { mutableStateOf(false) }
        var showSleepTimerSheet by rememberSaveable { mutableStateOf(false) }
        var showAudioSettingsSheet by rememberSaveable { mutableStateOf(false) }
        var showMoreMenu by rememberSaveable { mutableStateOf(false) }
        var isScrubbing by remember { mutableStateOf(false) }
        var scrubFraction by remember { mutableFloatStateOf(0f) }

        val activeArtworkUri = if (playbackState.isCurrentTrackOnline) {
            playbackState.currentArtworkUri
        } else {
            playbackState.currentTrackUri
        }
        var preferVisualizer by rememberSaveable { mutableStateOf(false) }
        var loadedArtworkUri by remember { mutableStateOf<Uri?>(null) }
        val hasLoadedArtwork = activeArtworkUri != null && loadedArtworkUri == activeArtworkUri
        val showVisualizer = preferVisualizer || !hasLoadedArtwork

        val visualizerBars by PlaybackRuntimeBridge.visualizerBars.collectAsStateWithLifecycle()

        var isLifecycleStarted by remember {
            mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        }

        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> isLifecycleStarted = true
                    Lifecycle.Event.ON_STOP -> isLifecycleStarted = false
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val shouldCaptureSpectrum = isLifecycleStarted && showVisualizer && playbackState.isPlaying
        DisposableEffect(shouldCaptureSpectrum) {
            PlaybackRuntimeBridge.setVisualizerActive(shouldCaptureSpectrum)
            onDispose {
                PlaybackRuntimeBridge.setVisualizerActive(false)
            }
        }

        val openQueueSheet = {
            onRefreshQueue()
            showQueueSheet = true
        }

        LaunchedEffect(playbackState.currentTrackId) {
            isScrubbing = false
        }

        BackHandler(
            enabled = !showQueueSheet &&
                !showTrackDetails &&
                !showSleepTimerSheet &&
                !showAudioSettingsSheet &&
                !showMoreMenu
        ) {
            onDismiss()
        }

        val displayedFraction = if (isScrubbing) scrubFraction else playbackState.progressFraction
        val displayedPositionMs = if (isScrubbing) {
            (scrubFraction * playbackState.durationMs).toLong()
        } else {
            playbackState.positionMs
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    containerHeightPx = size.height.toFloat()
                }
                .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                .background(SideBColors.Background)
                .pointerInput(Unit) {
                    val velocityTracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = {
                            velocityTracker.resetTracking()
                        },
                        onVerticalDrag = { change, dragAmount ->
                            if (isDismissingBySwipe) return@detectVerticalDragGestures
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            scope.launch {
                                val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                dragOffsetY.snapTo(next)
                            }
                        },
                        onDragEnd = {
                            if (isDismissingBySwipe) return@detectVerticalDragGestures
                            val velocityY = velocityTracker.calculateVelocity().y
                            val shouldDismiss = dragOffsetY.value > dismissDistancePx ||
                                (velocityY > dismissVelocityPx && dragOffsetY.value > minDragForFlingPx)

                            if (shouldDismiss) {
                                isDismissingBySwipe = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch {
                                    val targetY = containerHeightPx.takeIf { it > 0f }
                                        ?: (dismissDistancePx * 8f)
                                    dragOffsetY.animateTo(
                                        targetValue = targetY,
                                        animationSpec = tween(durationMillis = 180)
                                    )
                                    latestOnDismissBySwipe()
                                }
                            } else {
                                scope.launch {
                                    dragOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            if (isDismissingBySwipe) return@detectVerticalDragGestures
                            scope.launch {
                                dragOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                        }
                    )
                }
        ) {
            AmbientArtworkBackdrop(
                playbackState = playbackState,
                imageLoader = imageLoader,
                hasDynamicAccent = hasDynamicAccent
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp, vertical = 10.dp)
            ) {
                val isLandscape = maxWidth > maxHeight

                Column(modifier = Modifier.fillMaxSize()) {
                    NowPlayingTopBar(
                        playbackState = playbackState,
                        showMoreMenu = showMoreMenu,
                        onCollapse = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDismiss()
                        },
                        onOpenSleepTimer = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showSleepTimerSheet = true
                        },
                        onToggleMoreMenu = { showMoreMenu = it },
                        onAddToPlaylist = {
                            showMoreMenu = false
                            onAddToPlaylist()
                        },
                        onShowDetails = {
                            showMoreMenu = false
                            showTrackDetails = true
                        },
                        onNavigateToFolder = {
                            showMoreMenu = false
                            if (playbackState.currentFolderPath.isNotBlank()) {
                                onNavigateToFolder(playbackState.currentFolderPath)
                            }
                        },
                        onShare = {
                            showMoreMenu = false
                            playbackState.currentTrackUri?.let { uri ->
                                shareAudioTrack(context, uri, playbackState.currentTitle)
                            }
                        }
                    )

                    if (isLandscape) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(top = 8.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                val artSize = minOf(maxWidth, maxHeight, 320.dp)
                                NowPlayingArtworkCard(
                                    playbackState = playbackState,
                                    imageLoader = imageLoader,
                                    hasDynamicAccent = hasDynamicAccent,
                                    hasLoadedArtwork = hasLoadedArtwork,
                                    showVisualizer = showVisualizer,
                                    visualizerBars = visualizerBars,
                                    onArtworkLoaded = { uri -> loadedArtworkUri = uri },
                                    onArtworkError = { uri ->
                                        if (loadedArtworkUri == uri) {
                                            loadedArtworkUri = null
                                        }
                                    },
                                    onToggleVisualizer = {
                                        if (hasLoadedArtwork) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            preferVisualizer = !preferVisualizer
                                        }
                                    },
                                    size = artSize
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1.15f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceEvenly
                            ) {
                                NowPlayingControlsBlock(
                                    playbackState = playbackState,
                                    isFavorite = isFavorite,
                                    onlineDownloadState = onlineDownloadState,
                                    onDownloadCurrentOnlineTrack = onDownloadCurrentOnlineTrack,
                                    displayedFraction = displayedFraction,
                                    displayedPositionMs = displayedPositionMs,
                                    isScrubbing = isScrubbing,
                                    compact = true,
                                    onToggleFavorite = onToggleFavorite,
                                    onScrubChange = { fraction ->
                                        isScrubbing = true
                                        scrubFraction = fraction
                                    },
                                    onScrubFinish = {
                                        val targetMs = (scrubFraction * playbackState.durationMs).toLong()
                                        onSeekTo(targetMs)
                                        isScrubbing = false
                                    },
                                    onToggleShuffle = onToggleShuffle,
                                    onSkipPrevious = onSkipPrevious,
                                    onTogglePlayPause = onTogglePlayPause,
                                    onSkipNext = onSkipNext,
                                    onCycleRepeat = onCycleRepeat,
                                    showVisualizer = showVisualizer,
                                    canToggleVisualizer = hasLoadedArtwork,
                                    onToggleVisualizer = {
                                        if (hasLoadedArtwork) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            preferVisualizer = !preferVisualizer
                                        }
                                    },
                                    onOpenSleepTimer = { showSleepTimerSheet = true },
                                    onOpenAudioSettings = { showAudioSettingsSheet = true },
                                    onOpenEqualizer = onOpenEqualizer,
                                    onOpenQueue = openQueueSheet
                                )
                            }
                        }
                    } else {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val artSize = minOf(maxWidth, maxHeight, 340.dp)
                            NowPlayingArtworkCard(
                                playbackState = playbackState,
                                imageLoader = imageLoader,
                                hasDynamicAccent = hasDynamicAccent,
                                hasLoadedArtwork = hasLoadedArtwork,
                                showVisualizer = showVisualizer,
                                visualizerBars = visualizerBars,
                                onArtworkLoaded = { uri -> loadedArtworkUri = uri },
                                onArtworkError = { uri ->
                                    if (loadedArtworkUri == uri) {
                                        loadedArtworkUri = null
                                    }
                                },
                                onToggleVisualizer = {
                                    if (hasLoadedArtwork) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        preferVisualizer = !preferVisualizer
                                    }
                                },
                                size = artSize
                            )
                        }

                        NowPlayingControlsBlock(
                            playbackState = playbackState,
                            isFavorite = isFavorite,
                            onlineDownloadState = onlineDownloadState,
                            onDownloadCurrentOnlineTrack = onDownloadCurrentOnlineTrack,
                            displayedFraction = displayedFraction,
                            displayedPositionMs = displayedPositionMs,
                            isScrubbing = isScrubbing,
                            compact = false,
                            onToggleFavorite = onToggleFavorite,
                            onScrubChange = { fraction ->
                                isScrubbing = true
                                scrubFraction = fraction
                            },
                            onScrubFinish = {
                                val targetMs = (scrubFraction * playbackState.durationMs).toLong()
                                onSeekTo(targetMs)
                                isScrubbing = false
                            },
                            onToggleShuffle = onToggleShuffle,
                            onSkipPrevious = onSkipPrevious,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipNext = onSkipNext,
                            onCycleRepeat = onCycleRepeat,
                            showVisualizer = showVisualizer,
                            canToggleVisualizer = hasLoadedArtwork,
                            onToggleVisualizer = {
                                if (hasLoadedArtwork) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    preferVisualizer = !preferVisualizer
                                }
                            },
                            onOpenSleepTimer = { showSleepTimerSheet = true },
                            onOpenAudioSettings = { showAudioSettingsSheet = true },
                            onOpenEqualizer = onOpenEqualizer,
                            onOpenQueue = openQueueSheet
                        )
                    }
                }
            }
        }

        if (showQueueSheet) {
            QueueSheet(
                queue = playbackState.queue,
                currentIndex = playbackState.currentIndex,
                isPlaying = playbackState.isPlaying,
                shuffleEnabled = playbackState.shuffleEnabled,
                imageLoader = imageLoader,
                onSelectIndex = onPlayQueueIndex,
                onMoveItem = onMoveQueueItem,
                onRemoveItem = onRemoveQueueItem,
                onRestoreItem = onRestoreQueueItem,
                onDismiss = { showQueueSheet = false }
            )
        }

        if (showSleepTimerSheet) {
            SleepTimerSheet(
                sleepTimer = playbackState.sleepTimer,
                onSelectMinutes = onSetSleepTimerMinutes,
                onSelectEndOfTrack = onSetSleepTimerEndOfTrack,
                onCancelTimer = onCancelSleepTimer,
                onDismiss = { showSleepTimerSheet = false }
            )
        }

        if (showAudioSettingsSheet) {
            AudioSettingsSheet(
                audioSettings = playbackState.audioSettings,
                onSetPlaybackSpeed = onSetPlaybackSpeed,
                onDismiss = { showAudioSettingsSheet = false }
            )
        }

        if (showTrackDetails) {
            TrackDetailsSheet(
                info = TrackDetailsInfo(
                    title = playbackState.currentTitle,
                    artist = playbackState.currentArtist,
                    album = playbackState.currentAlbum,
                    durationMs = playbackState.durationMs,
                    folderPath = if (playbackState.isCurrentTrackOnline) {
                        stringResource(R.string.online_preview_source)
                    } else {
                        playbackState.currentFolderPath
                    },
                    sizeBytes = playbackState.currentSizeBytes
                ),
                onDismiss = { showTrackDetails = false }
            )
        }
    }
}

@Composable
private fun NowPlayingTopBar(
    playbackState: PlaybackUiState,
    showMoreMenu: Boolean,
    onCollapse: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onToggleMoreMenu: (Boolean) -> Unit,
    onAddToPlaylist: () -> Unit,
    onShowDetails: () -> Unit,
    onNavigateToFolder: () -> Unit,
    onShare: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val sleepTimer = playbackState.sleepTimer

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = onCollapse,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(SideBColors.SurfaceCard.copy(alpha = 0.72f))
                .border(1.dp, SideBColors.Outline.copy(alpha = 0.8f), CircleShape)
        ) {
            Icon(
                imageVector = SideBIcons.KeyboardArrowDown,
                contentDescription = "Свернуть плеер",
                tint = SideBColors.TextPrimary,
                modifier = Modifier.size(26.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            if (sleepTimer.isActive) {
                val badgeText = when {
                    sleepTimer.isFadingOut -> stringResource(R.string.sleep_timer_fading)
                    sleepTimer.mode == SleepTimerMode.END_OF_TRACK && sleepTimer.remainingMs > 0L -> {
                        "${stringResource(R.string.sleep_timer_end_of_track_short)} · ${formatSleepRemaining(sleepTimer.remainingMs)}"
                    }
                    sleepTimer.mode == SleepTimerMode.END_OF_TRACK -> {
                        stringResource(R.string.sleep_timer_end_of_track_short)
                    }
                    else -> formatSleepRemaining(sleepTimer.remainingMs)
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(SideBColors.AccentDim)
                        .border(
                            1.dp,
                            SideBColors.Accent.copy(alpha = 0.45f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable(onClick = onOpenSleepTimer)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.Bedtime,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SideBColors.Accent,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
            } else {
                Text(
                    text = stringResource(
                        if (playbackState.isCurrentTrackOnline) {
                            R.string.now_playing_preview_label
                        } else {
                            R.string.now_playing_label
                        }
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (playbackState.isCurrentTrackOnline) {
                        SideBColors.Accent
                    } else {
                        SideBColors.TextSecondary
                    },
                    maxLines = 1
                )
            }

            val albumLabel = playbackState.currentAlbum
                .takeIf { it.isNotBlank() && it != "Без альбома" }
                ?: stringResource(R.string.app_name)
            Text(
                text = albumLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleMoreMenu(true)
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(SideBColors.SurfaceCard.copy(alpha = 0.72f))
                    .border(1.dp, SideBColors.Outline.copy(alpha = 0.8f), CircleShape)
            ) {
                Icon(
                    imageVector = SideBIcons.MoreVert,
                    contentDescription = "Дополнительные действия",
                    tint = SideBColors.TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            DropdownMenu(
                expanded = showMoreMenu,
                onDismissRequest = { onToggleMoreMenu(false) },
                containerColor = SideBColors.SurfaceElevated,
                shape = RoundedCornerShape(16.dp)
            ) {
                if (!playbackState.isCurrentTrackOnline && !playbackState.currentTrackKey.isNullOrBlank()) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_add_to_playlist),
                                color = SideBColors.TextPrimary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = SideBIcons.PlaylistAdd,
                                contentDescription = null,
                                tint = SideBColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        onClick = onAddToPlaylist
                    )
                }

                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.track_details_title),
                            color = SideBColors.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = SideBIcons.Info,
                            contentDescription = null,
                            tint = SideBColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = onShowDetails
                )

                if (!playbackState.isCurrentTrackOnline && playbackState.currentFolderPath.isNotBlank()) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_go_to_folder),
                                color = SideBColors.TextPrimary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = SideBIcons.FolderOpen,
                                contentDescription = null,
                                tint = SideBColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        onClick = onNavigateToFolder
                    )
                }

                if (!playbackState.isCurrentTrackOnline && playbackState.currentTrackUri != null) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_share),
                                color = SideBColors.TextPrimary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = SideBIcons.Share,
                                contentDescription = null,
                                tint = SideBColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        onClick = onShare
                    )
                }
            }
        }
    }
}

@Composable
private fun NowPlayingArtworkCard(
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    hasDynamicAccent: Boolean,
    hasLoadedArtwork: Boolean,
    showVisualizer: Boolean,
    visualizerBars: FloatArray,
    onArtworkLoaded: (Uri) -> Unit,
    onArtworkError: (Uri) -> Unit,
    onToggleVisualizer: () -> Unit,
    size: Dp
) {
    val cardBorderColor = if (hasDynamicAccent || showVisualizer) {
        SideBColors.Accent.copy(alpha = 0.35f)
    } else {
        SideBColors.Outline.copy(alpha = 0.9f)
    }
    val artworkAlpha by animateFloatAsState(
        targetValue = if (showVisualizer) 0.22f else 1f,
        animationSpec = tween(durationMillis = 260),
        label = "artwork_visualizer_alpha"
    )
    val breathingScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1.0f else 0.93f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "artwork_breathing_scale"
    )
    val cardElevation by animateDpAsState(
        targetValue = if (playbackState.isPlaying) 18.dp else 4.dp,
        animationSpec = tween(durationMillis = 360),
        label = "artwork_elevation"
    )
    val cardShape = RoundedCornerShape(26.dp)

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = breathingScale
                scaleY = breathingScale
            }
            .shadow(
                elevation = cardElevation,
                shape = cardShape,
                ambientColor = SideBColors.Accent.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.65f)
            )
            .clip(cardShape)
            .background(SideBColors.SurfaceCard)
            .border(
                1.dp,
                cardBorderColor,
                cardShape
            )
            .clickable(enabled = hasLoadedArtwork, onClick = onToggleVisualizer),
        contentAlignment = Alignment.Center
    ) {
        if (playbackState.isCurrentTrackOnline) {
            val remoteArtworkUri = playbackState.currentArtworkUri
            if (remoteArtworkUri != null) {
                AsyncImage(
                    model = remoteArtworkUri,
                    contentDescription = "Обложка трека",
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Crop,
                    onSuccess = { onArtworkLoaded(remoteArtworkUri) },
                    onError = { onArtworkError(remoteArtworkUri) },
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(artworkAlpha)
                )
            }
        } else {
            val trackUri = playbackState.currentTrackUri
            if (trackUri != null) {
                AsyncImage(
                    model = remember(trackUri, playbackState.currentAlbumId) {
                        TrackArtwork(
                            trackUri = trackUri,
                            albumId = playbackState.currentAlbumId,
                            highRes = true
                        )
                    },
                    contentDescription = "Обложка трека",
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Crop,
                    onSuccess = { onArtworkLoaded(trackUri) },
                    onError = { onArtworkError(trackUri) },
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(artworkAlpha)
                )
            }
        }

        AnimatedVisibility(
            visible = showVisualizer,
            enter = fadeIn(animationSpec = tween(durationMillis = 240)),
            exit = fadeOut(animationSpec = tween(durationMillis = 200)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SideBColors.SurfaceCard.copy(alpha = if (hasLoadedArtwork) 0.58f else 0f))
            ) {
                SpectrumBarsVisualizer(
                    targetBars = visualizerBars,
                    isPlaying = playbackState.isPlaying,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (hasLoadedArtwork) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(SideBColors.Background.copy(alpha = 0.68f))
                    .border(
                        1.dp,
                        if (showVisualizer) {
                            SideBColors.Accent.copy(alpha = 0.55f)
                        } else {
                            SideBColors.Outline.copy(alpha = 0.75f)
                        },
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (showVisualizer) SideBIcons.Album else SideBIcons.GraphicEq,
                    contentDescription = stringResource(
                        if (showVisualizer) {
                            R.string.visualizer_show_artwork
                        } else {
                            R.string.visualizer_show_spectrum
                        }
                    ),
                    tint = if (showVisualizer) SideBColors.Accent else SideBColors.TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun NowPlayingControlsBlock(
    playbackState: PlaybackUiState,
    isFavorite: Boolean,
    onlineDownloadState: OnlineDownloadState?,
    onDownloadCurrentOnlineTrack: (() -> Unit)?,
    displayedFraction: Float,
    displayedPositionMs: Long,
    isScrubbing: Boolean,
    compact: Boolean,
    onToggleFavorite: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubFinish: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    showVisualizer: Boolean,
    canToggleVisualizer: Boolean,
    onToggleVisualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val verticalSpacing = if (compact) 8.dp else 14.dp
    val playButtonSize = if (compact) 64.dp else 72.dp

    val sleepActive = playbackState.sleepTimer.isActive
    val speedModified = abs(playbackState.audioSettings.playbackSpeed - 1.0f) >= 0.01f

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playbackState.currentTitle.ifEmpty { "Без названия" },
                    style = MaterialTheme.typography.headlineSmall,
                    color = SideBColors.TextPrimary,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = playbackState.currentArtist.ifEmpty { "Неизвестный исполнитель" },
                    style = MaterialTheme.typography.titleMedium,
                    color = SideBColors.TextSecondary,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (playbackState.isCurrentTrackOnline && onDownloadCurrentOnlineTrack != null) {
                    val state = onlineDownloadState ?: OnlineDownloadState.Idle
                    val isDownloaded = state is OnlineDownloadState.Downloaded
                    val isDownloading = state is OnlineDownloadState.Downloading
                    IconButton(
                        onClick = {
                            if (!isDownloading && !isDownloaded) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDownloadCurrentOnlineTrack()
                            }
                        },
                        enabled = !isDownloading,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (isDownloaded || isDownloading) SideBColors.AccentDim else SideBColors.SurfaceCard
                            )
                            .border(
                                1.dp,
                                if (isDownloaded || isDownloading) {
                                    SideBColors.Accent.copy(alpha = 0.45f)
                                } else {
                                    SideBColors.Outline
                                },
                                CircleShape
                            )
                    ) {
                        when (state) {
                            is OnlineDownloadState.Downloading -> {
                                if (state.progress >= 0f) {
                                    CircularProgressIndicator(
                                        progress = { state.progress.coerceIn(0f, 1f) },
                                        color = SideBColors.Accent,
                                        trackColor = SideBColors.Outline,
                                        strokeWidth = 2.2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    CircularProgressIndicator(
                                        color = SideBColors.Accent,
                                        strokeWidth = 2.2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            is OnlineDownloadState.Downloaded -> {
                                Icon(
                                    imageVector = SideBIcons.Check,
                                    contentDescription = stringResource(R.string.online_downloaded_badge),
                                    tint = SideBColors.Accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = SideBIcons.Download,
                                    contentDescription = stringResource(R.string.online_action_download),
                                    tint = SideBColors.Accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleFavorite()
                    },
                    modifier = Modifier
                        .size(if (playbackState.isCurrentTrackOnline) 44.dp else 48.dp)
                        .clip(CircleShape)
                        .background(
                            if (isFavorite) SideBColors.AccentDim else SideBColors.SurfaceCard
                        )
                        .border(
                            1.dp,
                            if (isFavorite) {
                                SideBColors.Accent.copy(alpha = 0.45f)
                            } else {
                                SideBColors.Outline
                            },
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = if (isFavorite) SideBIcons.Favorite else SideBIcons.FavoriteBorder,
                        contentDescription = if (isFavorite) "Убрать из избранного" else "В избранное",
                        tint = if (isFavorite) SideBColors.Accent else SideBColors.TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            SideBSeekSlider(
                value = displayedFraction,
                enabled = playbackState.durationMs > 0L,
                isScrubbing = isScrubbing,
                onValueChange = onScrubChange,
                onValueChangeFinished = onScrubFinish,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(displayedPositionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = SideBColors.TextSecondary
                )
                Text(
                    text = formatDuration(playbackState.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = SideBColors.TextSecondary
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleShuffle()
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = SideBIcons.Shuffle,
                    contentDescription = stringResource(R.string.action_shuffle),
                    tint = if (playbackState.shuffleEnabled) {
                        SideBColors.Accent
                    } else {
                        SideBColors.TextMuted
                    },
                    modifier = Modifier.size(23.dp)
                )
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSkipPrevious()
                },
                enabled = playbackState.hasPrevious,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    imageVector = SideBIcons.SkipPrevious,
                    contentDescription = "Предыдущий трек",
                    tint = if (playbackState.hasPrevious) {
                        SideBColors.TextPrimary
                    } else {
                        SideBColors.TextMuted
                    },
                    modifier = Modifier.size(34.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(playButtonSize)
                    .clip(CircleShape)
                    .background(SideBColors.Accent)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTogglePlayPause()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playbackState.isPlaying) {
                        SideBIcons.Pause
                    } else {
                        SideBIcons.PlayArrow
                    },
                    contentDescription = if (playbackState.isPlaying) "Пауза" else "Воспроизвести",
                    tint = SideBColors.OnAccent,
                    modifier = Modifier.size(if (compact) 32.dp else 36.dp)
                )
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSkipNext()
                },
                enabled = playbackState.hasNext,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    imageVector = SideBIcons.SkipNext,
                    contentDescription = "Следующий трек",
                    tint = if (playbackState.hasNext) {
                        SideBColors.TextPrimary
                    } else {
                        SideBColors.TextMuted
                    },
                    modifier = Modifier.size(34.dp)
                )
            }

            val repeatIcon = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) {
                SideBIcons.RepeatOne
            } else {
                SideBIcons.Repeat
            }
            val repeatActive = playbackState.repeatMode != Player.REPEAT_MODE_OFF

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCycleRepeat()
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = repeatIcon,
                    contentDescription = "Режим повтора",
                    tint = if (repeatActive) SideBColors.Accent else SideBColors.TextMuted,
                    modifier = Modifier.size(23.dp)
                )
            }
        }

        val eqActive = playbackState.audioSettings.equalizerEnabled &&
            playbackState.equalizerHardwareInfo.isSupported

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = if (compact) 2.dp else 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (sleepActive) SideBColors.AccentDim else SideBColors.SurfaceCard.copy(alpha = 0.85f)
                    )
                    .border(
                        0.75.dp,
                        if (sleepActive) SideBColors.Accent.copy(alpha = 0.5f) else SideBColors.Outline.copy(alpha = 0.8f),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenSleepTimer()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SideBIcons.Bedtime,
                    contentDescription = stringResource(R.string.sleep_timer_title),
                    tint = if (sleepActive) SideBColors.Accent else SideBColors.TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            Box(
                modifier = Modifier
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (speedModified) SideBColors.AccentDim else SideBColors.SurfaceCard.copy(alpha = 0.85f)
                    )
                    .border(
                        0.75.dp,
                        if (speedModified) SideBColors.Accent.copy(alpha = 0.5f) else SideBColors.Outline.copy(alpha = 0.8f),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenAudioSettings()
                    }
                    .padding(horizontal = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formatPlaybackSpeed(playbackState.audioSettings.playbackSpeed),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (speedModified) SideBColors.Accent else SideBColors.TextPrimary,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (eqActive) SideBColors.AccentDim else SideBColors.SurfaceCard.copy(alpha = 0.85f)
                    )
                    .border(
                        0.75.dp,
                        if (eqActive) SideBColors.Accent.copy(alpha = 0.5f) else SideBColors.Outline.copy(alpha = 0.8f),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenEqualizer()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SideBIcons.Equalizer,
                    contentDescription = stringResource(R.string.equalizer_title),
                    tint = if (eqActive) SideBColors.Accent else SideBColors.TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            if (canToggleVisualizer) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (showVisualizer) SideBColors.AccentDim else SideBColors.SurfaceCard.copy(alpha = 0.85f)
                        )
                        .border(
                            0.75.dp,
                            if (showVisualizer) SideBColors.Accent.copy(alpha = 0.5f) else SideBColors.Outline.copy(alpha = 0.8f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable(onClick = onToggleVisualizer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (showVisualizer) SideBIcons.Album else SideBIcons.GraphicEq,
                        contentDescription = stringResource(
                            if (showVisualizer) {
                                R.string.visualizer_show_artwork
                            } else {
                                R.string.visualizer_show_spectrum
                            }
                        ),
                        tint = if (showVisualizer) SideBColors.Accent else SideBColors.TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            val queueTitle = stringResource(R.string.queue_title)
            val queueLabel = if (playbackState.currentIndex >= 0 && playbackState.queueSize > 0) {
                "${playbackState.currentIndex + 1}/${playbackState.queueSize}"
            } else {
                queueTitle
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SideBColors.SurfaceCard.copy(alpha = 0.85f))
                    .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.8f), RoundedCornerShape(14.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenQueue()
                    }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = SideBIcons.QueueMusic,
                    contentDescription = queueTitle,
                    tint = SideBColors.Accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = queueLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = SideBColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SideBSeekSlider(
    value: Float,
    enabled: Boolean,
    isScrubbing: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val clampedValue = value.coerceIn(0f, 1f)
    val thumbSize by animateDpAsState(
        targetValue = if (isScrubbing) 16.dp else 10.dp,
        animationSpec = tween(durationMillis = 150),
        label = "seek_thumb_size"
    )
    val trackHeight by animateDpAsState(
        targetValue = if (isScrubbing) 6.dp else 3.dp,
        animationSpec = tween(durationMillis = 150),
        label = "seek_track_height"
    )
    val activeColor = if (enabled) SideBColors.Accent else SideBColors.TextMuted

    Slider(
        value = clampedValue,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier,
        thumb = {
            Box(
                modifier = Modifier.size(22.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(activeColor)
                )
            }
        },
        track = { sliderState ->
            val fraction = sliderState.value.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(SideBColors.Outline.copy(alpha = 0.75f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(activeColor)
                )
            }
        }
    )
}

@Composable
private fun AmbientArtworkBackdrop(
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    hasDynamicAccent: Boolean
) {
    val glowAlpha = if (hasDynamicAccent) 0.24f else 0.12f

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            SideBColors.Accent.copy(alpha = glowAlpha),
                            SideBColors.SurfaceElevated.copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        radius = 980f
                    )
                )
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val backdropModel: Any? = if (playbackState.isCurrentTrackOnline) {
                playbackState.currentArtworkUri
            } else {
                playbackState.currentTrackUri?.let { uri ->
                    TrackArtwork(
                        trackUri = uri,
                        albumId = playbackState.currentAlbumId,
                        highRes = false
                    )
                }
            }
            Crossfade(
                targetState = backdropModel,
                animationSpec = tween(durationMillis = 520),
                label = "ambient_backdrop_crossfade",
                modifier = Modifier.fillMaxSize()
            ) { model ->
                if (model != null) {
                    AsyncImage(
                        model = model,
                        contentDescription = null,
                        imageLoader = imageLoader,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.26f)
                            .blur(radius = 82.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to SideBColors.Background.copy(alpha = 0.52f),
                            0.42f to SideBColors.Background.copy(alpha = 0.76f),
                            0.74f to SideBColors.Background.copy(alpha = 0.95f),
                            1.0f to SideBColors.Background
                        )
                    )
                )
        )
    }
}
