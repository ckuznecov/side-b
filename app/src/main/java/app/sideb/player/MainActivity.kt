package app.sideb.player

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.sideb.player.data.normalizeTrackMatchKey
import app.sideb.player.player.PlayerViewModel
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.library.AddToPlaylistSheet
import app.sideb.player.ui.library.AppUpdateViewModel
import app.sideb.player.ui.library.LibraryScreen
import app.sideb.player.ui.library.LibraryViewModel
import app.sideb.player.ui.library.OnlineSearchViewModel
import app.sideb.player.ui.library.PlaylistNameDialog
import app.sideb.player.ui.library.LibraryTab
import app.sideb.player.ui.library.UpdateDialog
import app.sideb.player.ui.library.YandexImportSheet
import app.sideb.player.ui.library.YandexImportStage
import app.sideb.player.ui.library.VkMusicWebViewDialog
import app.sideb.player.ui.library.YandexImportViewModel
import app.sideb.player.ui.nowplaying.EqualizerSheet
import app.sideb.player.ui.nowplaying.NowPlayingScreen
import app.sideb.player.ui.theme.SideBColors
import app.sideb.player.ui.theme.SideBTheme
import coil.imageLoader
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            SideBApp()
        }
    }
}

@Composable
private fun SideBApp(
    libraryViewModel: LibraryViewModel = viewModel(),
    playerViewModel: PlayerViewModel = viewModel(),
    onlineSearchViewModel: OnlineSearchViewModel = viewModel(),
    appUpdateViewModel: AppUpdateViewModel = viewModel(),
    yandexImportViewModel: YandexImportViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val onlineState by onlineSearchViewModel.uiState.collectAsStateWithLifecycle()
    val updateState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()
    val yandexImportState by yandexImportViewModel.uiState.collectAsStateWithLifecycle()
    val imageLoader = remember(context) { context.imageLoader }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undoLabel = stringResource(R.string.action_undo)

    var hasRequestedPermissionOnce by rememberSaveable { mutableStateOf(false) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var skipNextExitAnimation by remember { mutableStateOf(false) }
    var nowPlayingPlaylistTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var nowPlayingCreatePlaylistKey by remember { mutableStateOf<String?>(null) }
    var showNowPlayingEqualizer by rememberSaveable { mutableStateOf(false) }
    var showYandexImportSheet by rememberSaveable { mutableStateOf(false) }
    var showVkWebViewDialog by rememberSaveable { mutableStateOf(false) }

    val permissionsToRequest = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasRequestedPermissionOnce = true
        libraryViewModel.onPermissionStatusChanged(hasAudioPermission(context))
    }

    LaunchedEffect(Unit) {
        libraryViewModel.onPermissionStatusChanged(hasAudioPermission(context))
        appUpdateViewModel.autoCheckIfNeeded()
    }

    LaunchedEffect(
        playbackState.isConnected,
        uiState.hasCompletedInitialScan,
        uiState.visibleTracks.size
    ) {
        if (playbackState.isConnected &&
            uiState.hasCompletedInitialScan &&
            uiState.visibleTracks.isNotEmpty()
        ) {
            playerViewModel.restoreLastPlaybackIfNeeded(uiState.visibleTracks)
        }
    }

    LaunchedEffect(playbackState.hasActiveTrack) {
        if (!playbackState.hasActiveTrack) {
            skipNextExitAnimation = false
            showNowPlaying = false
        }
    }

    LaunchedEffect(playerViewModel) {
        playerViewModel.errorEvents.collectLatest { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    LaunchedEffect(onlineSearchViewModel) {
        onlineSearchViewModel.messageEvents.collectLatest { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    LaunchedEffect(onlineSearchViewModel) {
        onlineSearchViewModel.downloadCompletedEvents.collectLatest {
            libraryViewModel.rescanLibrary(showPullIndicator = false)
        }
    }

    LaunchedEffect(appUpdateViewModel) {
        appUpdateViewModel.messageEvents.collectLatest { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = hasAudioPermission(context)
                libraryViewModel.onPermissionStatusChanged(granted)
                if (granted) {
                    libraryViewModel.onResumeRescanIfNeeded()
                }
                appUpdateViewModel.onResume(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SideBTheme(amoledMode = uiState.amoledMode) {
        if (!uiState.hasAudioPermission) {
            PermissionOnboardingScreen(
                showSettingsShortcut = hasRequestedPermissionOnce,
                showNotificationNote = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                onRequestPermission = { permissionLauncher.launch(permissionsToRequest) },
                onOpenSettings = { openAppSettings(context) }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SideBColors.Background)
            ) {
                LibraryScreen(
                    uiState = uiState,
                    onlineState = onlineState,
                    playbackState = playbackState,
                    imageLoader = imageLoader,
                    onRescan = { showPullIndicator ->
                        libraryViewModel.rescanLibrary(showPullIndicator = showPullIndicator)
                    },
                    onSelectTab = libraryViewModel::selectTab,
                    onOpenSettingsFolders = libraryViewModel::openSettingsFolders,
                    onCloseSettingsFolders = libraryViewModel::closeSettingsFolders,
                    onOpenFolder = libraryViewModel::openFolder,
                    onNavigateToFolder = libraryViewModel::navigateToFolder,
                    onCloseFolder = libraryViewModel::closeFolder,
                    onOpenFavoritesPlaylist = libraryViewModel::openFavoritesPlaylist,
                    onOpenRecentlyPlayed = libraryViewModel::openRecentlyPlayedPlaylist,
                    onOpenMostPlayed = libraryViewModel::openMostPlayedPlaylist,
                    onClearRecentHistory = {
                        libraryViewModel.clearRecentHistory()
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = context.getString(R.string.snackbar_history_cleared),
                                duration = SnackbarDuration.Short
                            )
                        }
                    },
                    onClearPlayStats = {
                        libraryViewModel.clearPlayStats()
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = context.getString(R.string.snackbar_stats_cleared),
                                duration = SnackbarDuration.Short
                            )
                        }
                    },
                    appVersionName = updateState.installedVersionName,
                    isCheckingUpdate = updateState.isChecking,
                    availableUpdateVersionName = updateState.availableUpdate?.versionName,
                    yandexImportProgressLabel = when (yandexImportState.stage) {
                        YandexImportStage.LOADING_PLAYLIST -> stringResource(R.string.yandex_import_loading_playlist)
                        YandexImportStage.MATCHING -> stringResource(
                            R.string.yandex_import_running_short,
                            yandexImportState.processedCount,
                            yandexImportState.totalTracks
                        )
                        else -> null
                    },
                    onCheckUpdates = appUpdateViewModel::onManualCheckClick,
                    onOpenYandexImport = { showYandexImportSheet = true },
                    onOpenPlaylist = libraryViewModel::openPlaylist,
                    onClosePlaylist = libraryViewModel::closePlaylist,
                    onCreatePlaylist = { name, initialTrackKey ->
                        libraryViewModel.createPlaylist(name, initialTrackKey) { createdName ->
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(
                                    message = context.getString(R.string.snackbar_playlist_created, createdName),
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    },
                    onRenamePlaylist = libraryViewModel::renamePlaylist,
                    onDeletePlaylist = { summary ->
                        libraryViewModel.deletePlaylist(summary.id)
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = context.getString(R.string.snackbar_playlist_deleted, summary.name),
                                duration = SnackbarDuration.Short
                            )
                        }
                    },
                    onToggleTrackInPlaylist = { summary, trackKey ->
                        libraryViewModel.toggleTrackInPlaylist(summary.id, trackKey) { added ->
                            if (added) {
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        message = context.getString(
                                            R.string.snackbar_track_added_to_playlist,
                                            summary.name
                                        ),
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            }
                        }
                    },
                    onAddTracksToPlaylist = libraryViewModel::addTracksToPlaylist,
                    onRemoveTrackFromPlaylist = { playlistId, playlistName, track, index ->
                        libraryViewModel.removeTrackFromPlaylist(playlistId, track.stableKey)
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = context.getString(
                                    R.string.snackbar_track_removed_from_playlist,
                                    playlistName,
                                    track.title
                                ),
                                actionLabel = undoLabel,
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                libraryViewModel.restoreTrackToPlaylist(playlistId, track.stableKey, index)
                            }
                        }
                    },
                    onMoveTrackInPlaylist = libraryViewModel::moveTrackInPlaylist,
                    onSetSearchActive = libraryViewModel::setSearchActive,
                    onSearchQueryChange = libraryViewModel::onSearchQueryChange,
                    onSetSortOption = libraryViewModel::setSortOption,
                    onToggleShortTracks = libraryViewModel::setShowShortTracks,
                    onToggleAmoledMode = libraryViewModel::setAmoledMode,
                    onToggleDynamicColors = libraryViewModel::setDynamicColorsEnabled,
                    onOnlineQueryChange = onlineSearchViewModel::onQueryChange,
                    onOnlineSearchSubmit = { onlineSearchViewModel.search() },
                    onOnlineSelectRecentQuery = { q -> onlineSearchViewModel.search(q) },
                    onOnlineRemoveRecentQuery = onlineSearchViewModel::removeRecentQuery,
                    onOnlineClearRecentQueries = onlineSearchViewModel::clearRecentQueries,
                    onOnlineRefresh = onlineSearchViewModel::refreshCurrentSearch,
                    onPlayOnlineTracks = playerViewModel::playOnlineTracks,
                    onToggleOnlineFavorite = { onlineTrack ->
                        libraryViewModel.toggleOnlineFavorite(onlineTrack) { added ->
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(
                                    message = context.getString(
                                        if (added) {
                                            R.string.snackbar_added_to_favorites
                                        } else {
                                            R.string.snackbar_removed_from_favorites
                                        },
                                        onlineTrack.title
                                    ),
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    },
                    onDownloadOnlineTrack = onlineSearchViewModel::downloadTrack,
                    onCancelOnlineDownload = onlineSearchViewModel::cancelDownload,
                    onSetPlaybackSpeed = playerViewModel::setPlaybackSpeed,
                    onSetSmoothFadeEnabled = playerViewModel::setSmoothFadeEnabled,
                    onSetGaplessEnabled = playerViewModel::setGaplessEnabled,
                    onSetEqualizerEnabled = playerViewModel::setEqualizerEnabled,
                    onSelectEqualizerPreset = playerViewModel::selectEqualizerPreset,
                    onSetEqualizerBandLevel = playerViewModel::setEqualizerBandLevel,
                    onResetEqualizer = playerViewModel::resetEqualizer,
                    onOpenSystemEqualizer = { playerViewModel.openSystemEqualizer(context) },
                    onApplyFolders = libraryViewModel::saveAllowedFolders,
                    onResetFolders = libraryViewModel::resetFolderWhitelist,
                    onToggleFavoriteTrack = libraryViewModel::toggleFavoriteTrack,
                    onHideTrack = { track ->
                        libraryViewModel.hideTrack(track.stableKey)
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = context.getString(R.string.snackbar_track_hidden, track.title),
                                actionLabel = undoLabel,
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                libraryViewModel.unhideTrack(track.stableKey)
                            }
                        }
                    },
                    onPlayTracks = playerViewModel::playTracks,
                    onPlayShuffled = playerViewModel::playShuffled,
                    onPlayNext = { track ->
                        playerViewModel.playNext(track)
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = context.getString(R.string.snackbar_play_next, track.title),
                                duration = SnackbarDuration.Short
                            )
                        }
                    },
                    onAddToQueueEnd = { track ->
                        playerViewModel.addToQueueEnd(track)
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = context.getString(R.string.snackbar_added_to_queue_end, track.title),
                                duration = SnackbarDuration.Short
                            )
                        }
                    },
                    onTogglePlayPause = playerViewModel::togglePlayPause,
                    onSkipPrevious = playerViewModel::skipToPrevious,
                    onSkipNext = playerViewModel::skipToNext,
                    onClosePlayer = {
                        skipNextExitAnimation = false
                        showNowPlaying = false
                        playerViewModel.stopAndClearPlayback()
                    },
                    onOpenNowPlaying = {
                        skipNextExitAnimation = false
                        showNowPlaying = true
                    }
                )

                AnimatedVisibility(
                    visible = showNowPlaying && playbackState.hasActiveTrack,
                    enter = slideInVertically(
                        animationSpec = tween(durationMillis = 280),
                        initialOffsetY = { it }
                    ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                    exit = if (skipNextExitAnimation) {
                        ExitTransition.None
                    } else {
                        slideOutVertically(
                            animationSpec = tween(durationMillis = 240),
                            targetOffsetY = { it }
                        ) + fadeOut(animationSpec = tween(durationMillis = 180))
                    }
                ) {
                    val currentTrackKey = playbackState.currentTrackKey
                    val currentOnlineId = playbackState.currentOnlineTrackId
                    val currentOnlineTrack = currentOnlineId?.let { id ->
                        onlineSearchViewModel.findKnownTrack(id)
                            ?: uiState.favoriteOnlineTracks.firstOrNull { it.id == id }
                            ?: playbackState.currentOnlineTrack
                    }
                    val currentOnlineDownloadState = currentOnlineId?.let { onlineState.downloadStates[it] }
                    val isCurrentFavorite = if (playbackState.isCurrentTrackOnline) {
                        val matchKey = normalizeTrackMatchKey(
                            playbackState.currentArtist,
                            playbackState.currentTitle
                        )
                        (currentOnlineId != null && currentOnlineId in uiState.favoriteOnlineTrackIds) ||
                            (matchKey.isNotEmpty() && matchKey in uiState.favoriteMatchKeys)
                    } else {
                        currentTrackKey != null && currentTrackKey in uiState.favoriteTrackKeys
                    }

                    NowPlayingScreen(
                        playbackState = playbackState,
                        isFavorite = isCurrentFavorite,
                        onlineDownloadState = currentOnlineDownloadState,
                        onDownloadCurrentOnlineTrack = currentOnlineTrack?.let { track ->
                            { onlineSearchViewModel.downloadTrack(track) }
                        },
                        imageLoader = imageLoader,
                        onToggleFavorite = {
                            if (playbackState.isCurrentTrackOnline) {
                                currentOnlineTrack?.let { onlineTrack ->
                                    libraryViewModel.toggleOnlineFavorite(onlineTrack) { added ->
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar(
                                                message = context.getString(
                                                    if (added) {
                                                        R.string.snackbar_added_to_favorites
                                                    } else {
                                                        R.string.snackbar_removed_from_favorites
                                                    },
                                                    onlineTrack.title
                                                ),
                                                duration = SnackbarDuration.Short
                                            )
                                        }
                                    }
                                }
                            } else {
                                currentTrackKey?.let(libraryViewModel::toggleFavorite)
                            }
                        },
                        onAddToPlaylist = {
                            if (!playbackState.isCurrentTrackOnline && !currentTrackKey.isNullOrBlank()) {
                                nowPlayingPlaylistTarget = currentTrackKey to playbackState.currentTitle
                            }
                        },
                        onTogglePlayPause = playerViewModel::togglePlayPause,
                        onSkipPrevious = playerViewModel::skipToPrevious,
                        onSkipNext = playerViewModel::skipToNext,
                        onSeekTo = playerViewModel::seekTo,
                        onToggleShuffle = playerViewModel::toggleShuffle,
                        onCycleRepeat = playerViewModel::cycleRepeatMode,
                        onRefreshQueue = playerViewModel::refreshQueue,
                        onPlayQueueIndex = playerViewModel::playQueueIndex,
                        onMoveQueueItem = playerViewModel::moveQueueItem,
                        onRemoveQueueItem = playerViewModel::removeFromQueue,
                        onRestoreQueueItem = playerViewModel::restoreToQueue,
                        onSetSleepTimerMinutes = playerViewModel::setSleepTimerMinutes,
                        onSetSleepTimerEndOfTrack = playerViewModel::setSleepTimerEndOfTrack,
                        onCancelSleepTimer = playerViewModel::cancelSleepTimer,
                        onSetPlaybackSpeed = playerViewModel::setPlaybackSpeed,
                        onOpenEqualizer = { showNowPlayingEqualizer = true },
                        onNavigateToFolder = { folderPath ->
                            skipNextExitAnimation = false
                            showNowPlaying = false
                            libraryViewModel.navigateToFolder(folderPath)
                        },
                        onDismiss = {
                            skipNextExitAnimation = false
                            showNowPlaying = false
                        },
                        onDismissBySwipe = {
                            skipNextExitAnimation = true
                            showNowPlaying = false
                        }
                    )
                }

                if (showNowPlayingEqualizer) {
                    EqualizerSheet(
                        audioSettings = playbackState.audioSettings,
                        hardwareInfo = playbackState.equalizerHardwareInfo,
                        onSetEnabled = playerViewModel::setEqualizerEnabled,
                        onSelectPreset = playerViewModel::selectEqualizerPreset,
                        onBandLevelChange = playerViewModel::setEqualizerBandLevel,
                        onReset = playerViewModel::resetEqualizer,
                        onOpenSystemEqualizer = { playerViewModel.openSystemEqualizer(context) },
                        onDismiss = { showNowPlayingEqualizer = false }
                    )
                }

                val targetNowPlaying = nowPlayingPlaylistTarget
                if (targetNowPlaying != null) {
                    AddToPlaylistSheet(
                        trackTitle = targetNowPlaying.second,
                        trackKey = targetNowPlaying.first,
                        playlists = uiState.playlists,
                        imageLoader = imageLoader,
                        onTogglePlaylist = { summary ->
                            libraryViewModel.toggleTrackInPlaylist(summary.id, targetNowPlaying.first) { added ->
                                if (added) {
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        snackbarHostState.showSnackbar(
                                            message = context.getString(
                                                R.string.snackbar_track_added_to_playlist,
                                                summary.name
                                            ),
                                            duration = SnackbarDuration.Short
                                        )
                                    }
                                }
                            }
                        },
                        onCreateNewPlaylist = {
                            nowPlayingPlaylistTarget = null
                            nowPlayingCreatePlaylistKey = targetNowPlaying.first
                        },
                        onDismiss = { nowPlayingPlaylistTarget = null }
                    )
                }

                val createKeyFromPlayer = nowPlayingCreatePlaylistKey
                if (createKeyFromPlayer != null) {
                    PlaylistNameDialog(
                        title = stringResource(R.string.playlist_create_new),
                        confirmLabel = stringResource(R.string.action_create),
                        onConfirm = { name ->
                            nowPlayingCreatePlaylistKey = null
                            libraryViewModel.createPlaylist(name, createKeyFromPlayer) { createdName ->
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        message = context.getString(
                                            R.string.snackbar_playlist_created,
                                            createdName
                                        ),
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            }
                        },
                        onDismiss = { nowPlayingCreatePlaylistKey = null }
                    )
                }

                if (showVkWebViewDialog) {
                    VkMusicWebViewDialog(
                        initialInput = yandexImportState.vkUrlInput,
                        onTracksCollected = { title, entries ->
                            showVkWebViewDialog = false
                            showYandexImportSheet = true
                            yandexImportViewModel.startImportFromEntries(
                                playlistTitle = title,
                                tracks = entries,
                                localTracks = uiState.visibleTracks,
                                favoriteTrackKeys = uiState.favoriteTrackKeys,
                                favoriteMatchKeys = uiState.favoriteMatchKeys
                            )
                        },
                        onDismiss = { showVkWebViewDialog = false }
                    )
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = SideBColors.SurfaceElevated,
                        contentColor = SideBColors.TextPrimary,
                        actionColor = SideBColors.Accent,
                        shape = RoundedCornerShape(16.dp)
                    )
                }
            }
        }

        if (showYandexImportSheet && !showVkWebViewDialog) {
            YandexImportSheet(
                state = yandexImportState,
                onSelectSource = yandexImportViewModel::onSelectSource,
                onUrlChange = yandexImportViewModel::onUrlChange,
                onVkUrlChange = yandexImportViewModel::onVkUrlChange,
                onStartImport = {
                    yandexImportViewModel.startImport(
                        localTracks = uiState.visibleTracks,
                        favoriteTrackKeys = uiState.favoriteTrackKeys,
                        favoriteMatchKeys = uiState.favoriteMatchKeys
                    )
                },
                onOpenVkBrowser = {
                    showVkWebViewDialog = true
                },
                onStopImport = yandexImportViewModel::stopImport,
                onReset = yandexImportViewModel::resetToInput,
                onOpenFavorites = {
                    showYandexImportSheet = false
                    libraryViewModel.openFavoritesPlaylist()
                },
                onSearchNotFoundTrack = { entry ->
                    showYandexImportSheet = false
                    libraryViewModel.selectTab(LibraryTab.ONLINE)
                    val query = "${entry.artist} ${entry.title}".trim()
                    onlineSearchViewModel.search(query)
                },
                onDismiss = { showYandexImportSheet = false }
            )
        }

        if (updateState.showDialog && updateState.availableUpdate != null) {
            UpdateDialog(
                state = updateState,
                onStartDownload = { appUpdateViewModel.startDownloadAndInstall(context) },
                onCancelDownload = appUpdateViewModel::cancelDownload,
                onOpenInstallPermission = { appUpdateViewModel.openInstallPermissionSettings(context) },
                onInstallNow = { appUpdateViewModel.installDownloadedUpdate(context) },
                onSkipVersion = appUpdateViewModel::skipCurrentUpdate,
                onDismiss = appUpdateViewModel::dismissDialog
            )
        }
    }
}

@Composable
private fun PermissionOnboardingScreen(
    showSettingsShortcut: Boolean,
    showNotificationNote: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = SideBColors.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SideBColors.AccentDim)
                        .border(
                            1.dp,
                            SideBColors.Accent.copy(alpha = 0.45f),
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SideBIcons.Album,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        color = SideBColors.TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.TextSecondary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(SideBColors.SurfaceCard)
                        .border(1.dp, SideBColors.Outline, RoundedCornerShape(24.dp))
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SideBColors.AccentDim),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SideBIcons.LibraryMusic,
                            contentDescription = null,
                            tint = SideBColors.Accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Text(
                        text = stringResource(R.string.onboarding_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = SideBColors.TextPrimary
                    )

                    Text(
                        text = stringResource(R.string.onboarding_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextSecondary
                    )

                    if (showNotificationNote) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SideBColors.Background)
                                .border(1.dp, SideBColors.Outline, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = SideBIcons.NotificationsActive,
                                contentDescription = null,
                                tint = SideBColors.Accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.onboarding_notifications_note),
                                style = MaterialTheme.typography.labelMedium,
                                color = SideBColors.TextSecondary
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onRequestPermission()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SideBColors.Accent,
                        contentColor = SideBColors.OnAccent
                    )
                ) {
                    Text(
                        text = stringResource(R.string.action_continue),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (showSettingsShortcut) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, SideBColors.Outline)
                    ) {
                        Icon(
                            imageVector = SideBIcons.Settings,
                            contentDescription = null,
                            tint = SideBColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_open_settings),
                            color = SideBColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}

private fun hasAudioPermission(context: Context): Boolean {
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    )
    context.startActivity(intent)
}
