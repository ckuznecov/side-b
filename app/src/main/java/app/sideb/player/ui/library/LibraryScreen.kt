package app.sideb.player.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.sideb.player.R
import app.sideb.player.data.AudioFolder
import app.sideb.player.data.OnlineTrack
import app.sideb.player.data.PlaylistSummary
import app.sideb.player.data.Track
import app.sideb.player.data.TrackArtwork
import app.sideb.player.data.TrackSortOption
import app.sideb.player.data.formatDuration
import app.sideb.player.data.normalizeTrackMatchKey
import app.sideb.player.data.toOnlineTrackOrNull
import app.sideb.player.player.BuiltInEqPreset
import app.sideb.player.player.PlaybackUiState
import app.sideb.player.ui.components.AnimatedEqIndicator
import app.sideb.player.ui.components.PlaylistArtMosaic
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.components.TrackCoverThumb
import app.sideb.player.ui.components.TrackDetailsInfo
import app.sideb.player.ui.components.TrackDetailsSheet
import app.sideb.player.ui.components.formatTotalCollectionDuration
import app.sideb.player.ui.components.shareAudioTrack
import app.sideb.player.ui.nowplaying.EqualizerSheet
import app.sideb.player.ui.theme.SideBColors
import coil.ImageLoader
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onlineState: OnlineSearchUiState,
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    onRescan: (Boolean) -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenSettingsFolders: () -> Unit,
    onCloseSettingsFolders: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onNavigateToFolder: (String) -> Unit,
    onCloseFolder: () -> Unit,
    onOpenFavoritesPlaylist: () -> Unit,
    onOpenRecentlyPlayed: () -> Unit,
    onOpenMostPlayed: () -> Unit,
    onClearRecentHistory: () -> Unit,
    onClearPlayStats: () -> Unit,
    appVersionName: String,
    isCheckingUpdate: Boolean,
    availableUpdateVersionName: String?,
    yandexImportProgressLabel: String?,
    onCheckUpdates: () -> Unit,
    onOpenYandexImport: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onClosePlaylist: () -> Unit,
    onCreatePlaylist: (String, String?) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (PlaylistSummary) -> Unit,
    onToggleTrackInPlaylist: (PlaylistSummary, String) -> Unit,
    onAddTracksToPlaylist: (String, List<String>) -> Unit,
    onRemoveTrackFromPlaylist: (String, String, Track, Int) -> Unit,
    onMoveTrackInPlaylist: (String, Int, Int) -> Unit,
    onSetSearchActive: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSetSortOption: (TrackSortOption) -> Unit,
    onToggleShortTracks: (Boolean) -> Unit,
    onToggleAmoledMode: (Boolean) -> Unit,
    onToggleDynamicColors: (Boolean) -> Unit,
    onOnlineQueryChange: (String) -> Unit,
    onOnlineSearchSubmit: () -> Unit,
    onOnlineSelectRecentQuery: (String) -> Unit,
    onOnlineRemoveRecentQuery: (String) -> Unit,
    onOnlineClearRecentQueries: () -> Unit,
    onOnlineRefresh: () -> Unit,
    onPlayOnlineTracks: (List<OnlineTrack>, Int, String) -> Unit,
    onToggleOnlineFavorite: (OnlineTrack) -> Unit,
    onDownloadOnlineTrack: (OnlineTrack) -> Unit,
    onCancelOnlineDownload: (Long) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetSmoothFadeEnabled: (Boolean) -> Unit,
    onSetGaplessEnabled: (Boolean) -> Unit,
    onSetEqualizerEnabled: (Boolean) -> Unit,
    onSelectEqualizerPreset: (BuiltInEqPreset) -> Unit,
    onSetEqualizerBandLevel: (Int, Int) -> Unit,
    onResetEqualizer: () -> Unit,
    onOpenSystemEqualizer: () -> Unit,
    onApplyFolders: (Set<String>) -> Unit,
    onResetFolders: () -> Unit,
    onToggleFavoriteTrack: (Track) -> Unit,
    onHideTrack: (Track) -> Unit,
    onPlayTracks: (List<Track>, Int, String) -> Unit,
    onPlayShuffled: (List<Track>, String) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueueEnd: (Track) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onClosePlayer: () -> Unit,
    onOpenNowPlaying: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var showFolderSheet by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var showEqualizerSheet by rememberSaveable { mutableStateOf(false) }
    var actionMenuTrack by remember { mutableStateOf<Track?>(null) }
    var detailsTrack by remember { mutableStateOf<Track?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<Track?>(null) }

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var createPlaylistInitialTrackKey by remember { mutableStateOf<String?>(null) }
    var playlistForActions by remember { mutableStateOf<PlaylistSummary?>(null) }
    var playlistToRename by remember { mutableStateOf<PlaylistSummary?>(null) }
    var playlistToDelete by remember { mutableStateOf<PlaylistSummary?>(null) }
    var addTracksTargetPlaylist by remember { mutableStateOf<PlaylistSummary?>(null) }
    var isReorderingPlaylist by rememberSaveable { mutableStateOf(false) }

    val tracksListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()
    val foldersListState = rememberLazyListState()
    val playlistsOverviewListState = rememberLazyListState()
    val openedPlaylistListState = rememberLazyListState()
    val openedFolderListState = rememberLazyListState()
    val onlineListState = rememberLazyListState()
    val searchListState = rememberLazyListState()

    val downloadedFileNamesLower = remember(uiState.visibleTracks) {
        uiState.visibleTracks
            .mapNotNull { it.displayName.trim().lowercase(Locale.ROOT).takeIf { name -> name.isNotEmpty() } }
            .toSet()
    }
    val downloadedArtistTitleLower = remember(uiState.visibleTracks) {
        uiState.visibleTracks
            .mapNotNull { normalizeTrackMatchKey(it.artist, it.title).takeIf { key -> key.isNotEmpty() } }
            .toSet()
    }

    val quickStartTracks = remember(uiState.recentlyPlayedTracks, uiState.favoriteTracks) {
        val merged = ArrayList<Track>(10)
        val seen = HashSet<String>(10)
        for (track in uiState.recentlyPlayedTracks) {
            if (seen.add(track.stableKey)) {
                merged.add(track)
                if (merged.size == 10) break
            }
        }
        if (merged.size < 10) {
            for (track in uiState.favoriteTracks) {
                if (seen.add(track.stableKey)) {
                    merged.add(track)
                    if (merged.size == 10) break
                }
            }
        }
        merged
    }

    LaunchedEffect(uiState.openedFolderPath) {
        if (uiState.openedFolderPath != null) {
            openedFolderListState.scrollToItem(0)
        }
    }

    LaunchedEffect(uiState.openedPlaylistId) {
        isReorderingPlaylist = false
        if (uiState.openedPlaylistId != null) {
            openedPlaylistListState.scrollToItem(0)
        }
    }

    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    val isFolderOpened = uiState.selectedTab == LibraryTab.SETTINGS && uiState.openedFolderPath != null
    val isSettingsFoldersOpened = uiState.selectedTab == LibraryTab.SETTINGS &&
        uiState.isSettingsFoldersOpen &&
        !isFolderOpened

    val canHandleBack = uiState.isSearchActive ||
        isReorderingPlaylist ||
        isFolderOpened ||
        isSettingsFoldersOpened ||
        (uiState.selectedTab == LibraryTab.PLAYLISTS && uiState.openedPlaylistId != null) ||
        uiState.selectedTab != LibraryTab.TRACKS

    BackHandler(enabled = canHandleBack) {
        when {
            uiState.isSearchActive -> onSetSearchActive(false)
            isReorderingPlaylist -> isReorderingPlaylist = false
            isFolderOpened -> onCloseFolder()
            isSettingsFoldersOpened -> onCloseSettingsFolders()
            uiState.selectedTab == LibraryTab.PLAYLISTS && uiState.openedPlaylistId != null -> onClosePlaylist()
            uiState.selectedTab != LibraryTab.TRACKS -> onSelectTab(LibraryTab.TRACKS)
        }
    }

    val ambientColor by animateColorAsState(
        targetValue = if (uiState.dynamicColorsEnabled && playbackState.dynamicAccentColor != null) {
            playbackState.dynamicAccentColor
        } else {
            SideBColors.Accent
        },
        animationSpec = tween(durationMillis = 520),
        label = "library_ambient_glow"
    )
    val ambientAlpha = if (uiState.amoledMode) 0.11f else 0.14f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SideBColors.Background)
    ) {
        // Тёплое студийное свечение в верхней части экрана
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ambientColor.copy(alpha = ambientAlpha),
                            0.55f to ambientColor.copy(alpha = ambientAlpha * 0.28f),
                            1.0f to Color.Transparent
                        )
                    )
                )
        )

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                LibraryTopBar(
                    uiState = uiState,
                    onlineState = onlineState,
                    onBackClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        when {
                            uiState.isSearchActive -> onSetSearchActive(false)
                            isFolderOpened -> onCloseFolder()
                            isSettingsFoldersOpened -> onCloseSettingsFolders()
                            uiState.selectedTab == LibraryTab.PLAYLISTS && uiState.openedPlaylistId != null -> {
                                isReorderingPlaylist = false
                                onClosePlaylist()
                            }
                        }
                    },
                    onOpenSearch = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetSearchActive(true)
                    },
                    onRescan = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRescan(false)
                    },
                    onRefreshOnline = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOnlineRefresh()
                    }
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.22f to SideBColors.Background.copy(alpha = 0.88f),
                                    0.45f to SideBColors.Background
                                )
                            )
                        )
                ) {
                    val showMiniPlayer = playbackState.hasActiveTrack &&
                        (!uiState.isSearchActive || !isImeVisible) &&
                        !(uiState.selectedTab == LibraryTab.ONLINE && isImeVisible)

                    AnimatedVisibility(
                        visible = showMiniPlayer,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
                    ) {
                        MiniPlayerBar(
                            state = playbackState,
                            imageLoader = imageLoader,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipPrevious = onSkipPrevious,
                            onSkipNext = onSkipNext,
                            onClosePlayer = onClosePlayer,
                            onOpenNowPlaying = onOpenNowPlaying
                        )
                    }

                    if (uiState.isSearchActive) {
                        BottomSearchBar(
                            query = uiState.searchQuery,
                            onQueryChange = onSearchQueryChange,
                            onClose = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetSearchActive(false)
                            }
                        )
                    } else {
                        SideBBottomNavBar(
                            selectedTab = uiState.selectedTab,
                            onSelectTab = { tab ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(tab)
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val scanError = uiState.scanErrorMessage
                if (scanError != null && uiState.totalTracksOnDevice > 0 && uiState.selectedTab != LibraryTab.ONLINE) {
                    ScanErrorBanner(
                        message = scanError,
                        onRetry = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRescan(false)
                        }
                    )
                }

                if (uiState.isSearchActive) {
                    val searchSourceId = "search:${uiState.searchQuery.trim().lowercase()}"
                    SearchContent(
                        query = uiState.searchQuery,
                        results = uiState.searchResults,
                        favoriteTrackKeys = uiState.favoriteTrackKeys,
                        playbackState = playbackState,
                        imageLoader = imageLoader,
                        listState = searchListState,
                        onPlayTrackAt = { index ->
                            onPlayTracks(uiState.searchResults, index, searchSourceId)
                        },
                        onToggleFavorite = onToggleFavoriteTrack,
                        onOpenTrackMenu = { actionMenuTrack = it }
                    )
                } else if (uiState.selectedTab == LibraryTab.ONLINE) {
                    val onlineSourceId = "online:${onlineState.lastSearchedQuery.trim().lowercase(Locale.ROOT)}"
                    OnlineSearchContent(
                        onlineState = onlineState,
                        playbackState = playbackState,
                        favoriteOnlineTrackIds = uiState.favoriteOnlineTrackIds,
                        favoriteMatchKeys = uiState.favoriteMatchKeys,
                        downloadedFileNamesLower = downloadedFileNamesLower,
                        downloadedArtistTitleLower = downloadedArtistTitleLower,
                        imageLoader = imageLoader,
                        listState = onlineListState,
                        onQueryChange = onOnlineQueryChange,
                        onSubmitSearch = onOnlineSearchSubmit,
                        onSelectRecentQuery = onOnlineSelectRecentQuery,
                        onRemoveRecentQuery = onOnlineRemoveRecentQuery,
                        onClearRecentQueries = onOnlineClearRecentQueries,
                        onPlayTrackAt = { index ->
                            onPlayOnlineTracks(onlineState.results, index, onlineSourceId)
                        },
                        onToggleFavorite = onToggleOnlineFavorite,
                        onDownloadTrack = onDownloadOnlineTrack,
                        onCancelDownload = onCancelOnlineDownload
                    )
                } else {
                    val pullRefreshState = rememberPullToRefreshState()

                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRescan(true)
                        },
                        state = pullRefreshState,
                        indicator = {
                            PullToRefreshDefaults.Indicator(
                                modifier = Modifier.align(Alignment.TopCenter),
                                isRefreshing = uiState.isRefreshing,
                                state = pullRefreshState,
                                containerColor = SideBColors.SurfaceElevated,
                                color = SideBColors.Accent
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        when {
                            uiState.selectedTab == LibraryTab.SETTINGS &&
                                !uiState.isSettingsFoldersOpen &&
                                uiState.openedFolderPath == null -> {
                                val existingFolderPaths = remember(uiState.allFolders) {
                                    uiState.allFolders.map { it.path }.toSet()
                                }
                                val selectedFoldersCount = remember(
                                    existingFolderPaths,
                                    uiState.allowedFolders,
                                    uiState.whitelistConfigured
                                ) {
                                    if (uiState.whitelistConfigured) {
                                        uiState.allowedFolders.intersect(existingFolderPaths).size
                                    } else {
                                        uiState.allFolders.size
                                    }
                                }
                                SettingsContent(
                                    visibleFoldersCount = uiState.visibleFolders.size,
                                    allFoldersCount = uiState.allFolders.size,
                                    whitelistConfigured = uiState.whitelistConfigured,
                                    selectedFoldersCount = selectedFoldersCount,
                                    showShortTracks = uiState.showShortTracks,
                                    isScanning = uiState.isScanning,
                                    audioSettings = playbackState.audioSettings,
                                    equalizerHardwareInfo = playbackState.equalizerHardwareInfo,
                                    amoledMode = uiState.amoledMode,
                                    dynamicColorsEnabled = uiState.dynamicColorsEnabled,
                                    recentCount = uiState.recentlyPlayedTracks.size,
                                    mostPlayedCount = uiState.mostPlayedTracks.size,
                                    appVersionName = appVersionName,
                                    isCheckingUpdate = isCheckingUpdate,
                                    availableUpdateVersionName = availableUpdateVersionName,
                                    yandexImportProgressLabel = yandexImportProgressLabel,
                                    listState = settingsListState,
                                    onOpenFolders = onOpenSettingsFolders,
                                    onOpenWhitelist = { showFolderSheet = true },
                                    onToggleShortTracks = onToggleShortTracks,
                                    onRescan = { onRescan(false) },
                                    onOpenEqualizer = { showEqualizerSheet = true },
                                    onSetPlaybackSpeed = onSetPlaybackSpeed,
                                    onSetSmoothFadeEnabled = onSetSmoothFadeEnabled,
                                    onSetGaplessEnabled = onSetGaplessEnabled,
                                    onToggleAmoledMode = onToggleAmoledMode,
                                    onToggleDynamicColors = onToggleDynamicColors,
                                    onClearRecentHistory = onClearRecentHistory,
                                    onClearPlayStats = onClearPlayStats,
                                    onCheckUpdates = onCheckUpdates,
                                    onOpenYandexImport = onOpenYandexImport
                                )
                            }

                            uiState.isScanning && !uiState.hasCompletedInitialScan -> {
                                ScanningPlaceholder()
                            }

                            scanError != null && uiState.totalTracksOnDevice == 0 -> {
                                EmptyLibraryCard(
                                    title = "Ошибка чтения медиатеки",
                                    subtitle = scanError,
                                    actionLabel = stringResource(R.string.action_rescan),
                                    onAction = { onRescan(false) }
                                )
                            }

                            uiState.totalTracksOnDevice == 0 && uiState.hasCompletedInitialScan && uiState.selectedTab != LibraryTab.PLAYLISTS -> {
                                EmptyLibraryCard(
                                    title = stringResource(R.string.empty_device_title),
                                    subtitle = stringResource(R.string.empty_device_subtitle),
                                    actionLabel = stringResource(R.string.action_rescan),
                                    onAction = { onRescan(false) }
                                )
                            }

                            uiState.visibleTracks.isEmpty() && uiState.whitelistConfigured && uiState.selectedTab != LibraryTab.PLAYLISTS -> {
                                val totalLabel = pluralStringResource(
                                    R.plurals.tracks_count,
                                    uiState.totalTracksOnDevice,
                                    uiState.totalTracksOnDevice
                                )
                                EmptyLibraryCard(
                                    title = stringResource(R.string.empty_filtered_title),
                                    subtitle = "Сейчас фильтр скрывает все $totalLabel на телефоне.",
                                    actionLabel = stringResource(R.string.action_choose_folders),
                                    onAction = { showFolderSheet = true }
                                )
                            }

                            uiState.selectedTab == LibraryTab.TRACKS -> {
                                val tracksSourceId = "tracks:${uiState.sortOption.name}"
                                TracksListContent(
                                    tracks = uiState.visibleTracks,
                                    sortOption = uiState.sortOption,
                                    favoriteTrackKeys = uiState.favoriteTrackKeys,
                                    playbackState = playbackState,
                                    imageLoader = imageLoader,
                                    listState = tracksListState,
                                    showFolderSubtitle = false,
                                    quickStartTracks = if (quickStartTracks.size >= 2) quickStartTracks else emptyList(),
                                    onPlayQuickStartAt = { index ->
                                        onPlayTracks(quickStartTracks, index, "quick_start")
                                    },
                                    onShuffleAll = { onPlayShuffled(uiState.visibleTracks, tracksSourceId) },
                                    onOpenSort = { showSortSheet = true },
                                    onPlayTrackAt = { index ->
                                        onPlayTracks(uiState.visibleTracks, index, tracksSourceId)
                                    },
                                    onToggleFavorite = onToggleFavoriteTrack,
                                    onOpenTrackMenu = { actionMenuTrack = it }
                                )
                            }

                            uiState.selectedTab == LibraryTab.SETTINGS -> {
                                if (uiState.openedFolderPath != null) {
                                    val folderSourceId = "folder:${uiState.openedFolderPath}:${uiState.sortOption.name}"
                                    TracksListContent(
                                        tracks = uiState.openedFolderTracks,
                                        sortOption = uiState.sortOption,
                                        favoriteTrackKeys = uiState.favoriteTrackKeys,
                                        playbackState = playbackState,
                                        imageLoader = imageLoader,
                                        listState = openedFolderListState,
                                        showFolderSubtitle = false,
                                        onShuffleAll = {
                                            onPlayShuffled(uiState.openedFolderTracks, folderSourceId)
                                        },
                                        onOpenSort = { showSortSheet = true },
                                        onPlayTrackAt = { index ->
                                            onPlayTracks(uiState.openedFolderTracks, index, folderSourceId)
                                        },
                                        onToggleFavorite = onToggleFavoriteTrack,
                                        onOpenTrackMenu = { actionMenuTrack = it }
                                    )
                                } else {
                                    FoldersListContent(
                                        folders = uiState.visibleFolders,
                                        whitelistConfigured = uiState.whitelistConfigured,
                                        listState = foldersListState,
                                        onOpenFolder = { folder ->
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onOpenFolder(folder.path)
                                        },
                                        onOpenWhitelist = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            showFolderSheet = true
                                        }
                                    )
                                }
                            }

                            uiState.selectedTab == LibraryTab.PLAYLISTS -> {
                                when {
                                    uiState.isOpenedPlaylistFavorites -> {
                                        if (uiState.favoriteTracks.isEmpty()) {
                                            EmptyLibraryCard(
                                                title = stringResource(R.string.empty_favorites_title),
                                                subtitle = stringResource(R.string.empty_favorites_subtitle),
                                                actionLabel = stringResource(R.string.action_go_to_tracks),
                                                onAction = { onSelectTab(LibraryTab.TRACKS) }
                                            )
                                        } else {
                                            val favoritesSourceId = "favorites:${uiState.sortOption.name}"
                                            TracksListContent(
                                                tracks = uiState.favoriteTracks,
                                                sortOption = uiState.sortOption,
                                                favoriteTrackKeys = uiState.favoriteTrackKeys,
                                                playbackState = playbackState,
                                                imageLoader = imageLoader,
                                                listState = openedPlaylistListState,
                                                showFolderSubtitle = false,
                                                editorialTitle = stringResource(R.string.tab_favorites),
                                                editorialIcon = SideBIcons.Favorite,
                                                onPlayAll = {
                                                    onPlayTracks(uiState.favoriteTracks, 0, favoritesSourceId)
                                                },
                                                onShuffleAll = {
                                                    onPlayShuffled(uiState.favoriteTracks, favoritesSourceId)
                                                },
                                                onOpenSort = { showSortSheet = true },
                                                onPlayTrackAt = { index ->
                                                    onPlayTracks(uiState.favoriteTracks, index, favoritesSourceId)
                                                },
                                                onToggleFavorite = onToggleFavoriteTrack,
                                                onOpenTrackMenu = { actionMenuTrack = it }
                                            )
                                        }
                                    }

                                    uiState.isOpenedPlaylistRecent -> {
                                        if (uiState.recentlyPlayedTracks.isEmpty()) {
                                            EmptyLibraryCard(
                                                title = stringResource(R.string.empty_recent_title),
                                                subtitle = stringResource(R.string.empty_recent_subtitle),
                                                actionLabel = stringResource(R.string.action_go_to_tracks),
                                                onAction = { onSelectTab(LibraryTab.TRACKS) }
                                            )
                                        } else {
                                            HistoryStatsTracksContent(
                                                collectionTitle = stringResource(R.string.recently_played_title),
                                                collectionIcon = SideBIcons.History,
                                                tracks = uiState.recentlyPlayedTracks,
                                                trackPlayCounts = null,
                                                clearActionLabel = stringResource(R.string.action_clear_history),
                                                favoriteTrackKeys = uiState.favoriteTrackKeys,
                                                playbackState = playbackState,
                                                imageLoader = imageLoader,
                                                listState = openedPlaylistListState,
                                                onPlayAll = {
                                                    onPlayTracks(uiState.recentlyPlayedTracks, 0, "recent")
                                                },
                                                onShuffleAll = {
                                                    onPlayShuffled(uiState.recentlyPlayedTracks, "recent")
                                                },
                                                onClearAction = onClearRecentHistory,
                                                onPlayTrackAt = { index ->
                                                    onPlayTracks(uiState.recentlyPlayedTracks, index, "recent")
                                                },
                                                onToggleFavorite = onToggleFavoriteTrack,
                                                onOpenTrackMenu = { actionMenuTrack = it }
                                            )
                                        }
                                    }

                                    uiState.isOpenedPlaylistMostPlayed -> {
                                        if (uiState.mostPlayedTracks.isEmpty()) {
                                            EmptyLibraryCard(
                                                title = stringResource(R.string.empty_most_played_title),
                                                subtitle = stringResource(R.string.empty_most_played_subtitle),
                                                actionLabel = stringResource(R.string.action_go_to_tracks),
                                                onAction = { onSelectTab(LibraryTab.TRACKS) }
                                            )
                                        } else {
                                            HistoryStatsTracksContent(
                                                collectionTitle = stringResource(R.string.most_played_title),
                                                collectionIcon = SideBIcons.BarChart,
                                                tracks = uiState.mostPlayedTracks,
                                                trackPlayCounts = uiState.trackPlayCounts,
                                                clearActionLabel = stringResource(R.string.action_clear_stats),
                                                favoriteTrackKeys = uiState.favoriteTrackKeys,
                                                playbackState = playbackState,
                                                imageLoader = imageLoader,
                                                listState = openedPlaylistListState,
                                                onPlayAll = {
                                                    onPlayTracks(uiState.mostPlayedTracks, 0, "most_played")
                                                },
                                                onShuffleAll = {
                                                    onPlayShuffled(uiState.mostPlayedTracks, "most_played")
                                                },
                                                onClearAction = onClearPlayStats,
                                                onPlayTrackAt = { index ->
                                                    onPlayTracks(uiState.mostPlayedTracks, index, "most_played")
                                                },
                                                onToggleFavorite = onToggleFavoriteTrack,
                                                onOpenTrackMenu = { actionMenuTrack = it }
                                            )
                                        }
                                    }

                                    uiState.openedPlaylistId != null -> {
                                        val openedSummary = uiState.playlists.firstOrNull {
                                            it.id == uiState.openedPlaylistId
                                        }
                                        if (openedSummary != null) {
                                            if (openedSummary.tracks.isEmpty()) {
                                                EmptyLibraryCard(
                                                    title = stringResource(R.string.playlist_empty_title),
                                                    subtitle = stringResource(R.string.playlist_empty_subtitle),
                                                    actionLabel = stringResource(R.string.action_add_tracks),
                                                    onAction = { addTracksTargetPlaylist = openedSummary }
                                                )
                                            } else {
                                                val playlistSourceId = "playlist:${openedSummary.id}"
                                                CustomPlaylistTracksContent(
                                                    summary = openedSummary,
                                                    favoriteTrackKeys = uiState.favoriteTrackKeys,
                                                    playbackState = playbackState,
                                                    imageLoader = imageLoader,
                                                    listState = openedPlaylistListState,
                                                    isReordering = isReorderingPlaylist,
                                                    onToggleReordering = {
                                                        isReorderingPlaylist = !isReorderingPlaylist
                                                    },
                                                    onPlayAll = {
                                                        onPlayTracks(openedSummary.tracks, 0, playlistSourceId)
                                                    },
                                                    onShuffle = {
                                                        onPlayShuffled(openedSummary.tracks, playlistSourceId)
                                                    },
                                                    onOpenAddTracks = {
                                                        addTracksTargetPlaylist = openedSummary
                                                    },
                                                    onPlayTrackAt = { index ->
                                                        onPlayTracks(openedSummary.tracks, index, playlistSourceId)
                                                    },
                                                    onToggleFavorite = onToggleFavoriteTrack,
                                                    onOpenTrackMenu = { actionMenuTrack = it },
                                                    onRemoveTrack = { track, index ->
                                                        onRemoveTrackFromPlaylist(
                                                            openedSummary.id,
                                                            openedSummary.name,
                                                            track,
                                                            index
                                                        )
                                                    },
                                                    onMoveTrack = { from, to ->
                                                        onMoveTrackInPlaylist(openedSummary.id, from, to)
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    else -> {
                                        PlaylistsOverviewContent(
                                            favoriteTracks = uiState.favoriteTracks,
                                            recentCount = uiState.recentlyPlayedTracks.size,
                                            mostPlayedCount = uiState.mostPlayedTracks.size,
                                            playlists = uiState.playlists,
                                            imageLoader = imageLoader,
                                            listState = playlistsOverviewListState,
                                            onOpenFavorites = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenFavoritesPlaylist()
                                            },
                                            onShuffleFavorites = {
                                                if (uiState.favoriteTracks.isNotEmpty()) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onPlayShuffled(uiState.favoriteTracks, "favorites_quick")
                                                }
                                            },
                                            onOpenRecentlyPlayed = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenRecentlyPlayed()
                                            },
                                            onOpenMostPlayed = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenMostPlayed()
                                            },
                                            yandexImportProgressLabel = yandexImportProgressLabel,
                                            onOpenYandexImport = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenYandexImport()
                                            },
                                            onCreatePlaylistClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                createPlaylistInitialTrackKey = null
                                                showCreatePlaylistDialog = true
                                            },
                                            onOpenPlaylist = { summary ->
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenPlaylist(summary.id)
                                            },
                                            onOpenPlaylistMenu = { summary ->
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                playlistForActions = summary
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFolderSheet) {
        FolderFilterSheet(
            folders = uiState.allFolders,
            whitelistConfigured = uiState.whitelistConfigured,
            allowedFolders = uiState.allowedFolders,
            onApply = onApplyFolders,
            onResetToAll = onResetFolders,
            onDismiss = { showFolderSheet = false }
        )
    }

    if (showEqualizerSheet) {
        EqualizerSheet(
            audioSettings = playbackState.audioSettings,
            hardwareInfo = playbackState.equalizerHardwareInfo,
            onSetEnabled = onSetEqualizerEnabled,
            onSelectPreset = onSelectEqualizerPreset,
            onBandLevelChange = onSetEqualizerBandLevel,
            onReset = onResetEqualizer,
            onOpenSystemEqualizer = onOpenSystemEqualizer,
            onDismiss = { showEqualizerSheet = false }
        )
    }

    if (showSortSheet) {
        SortOptionsSheet(
            currentOption = uiState.sortOption,
            onSelect = { option ->
                onSetSortOption(option)
                showSortSheet = false
            },
            onDismiss = { showSortSheet = false }
        )
    }

    val selectedMenuTrack = actionMenuTrack
    if (selectedMenuTrack != null) {
        val currentCustomPlaylist = if (
            !uiState.isSearchActive &&
            uiState.selectedTab == LibraryTab.PLAYLISTS &&
            !uiState.isOpenedPlaylistFavorites &&
            !uiState.isOpenedPlaylistRecent &&
            !uiState.isOpenedPlaylistMostPlayed &&
            uiState.openedPlaylistId != null
        ) {
            uiState.playlists.firstOrNull { it.id == uiState.openedPlaylistId }
        } else {
            null
        }

        TrackActionsSheet(
            track = selectedMenuTrack,
            imageLoader = imageLoader,
            onPlayNext = {
                actionMenuTrack = null
                onPlayNext(selectedMenuTrack)
            },
            onAddToQueueEnd = {
                actionMenuTrack = null
                onAddToQueueEnd(selectedMenuTrack)
            },
            onAddToPlaylist = {
                actionMenuTrack = null
                addToPlaylistTrack = selectedMenuTrack
            },
            onRemoveFromPlaylist = currentCustomPlaylist?.let { playlist ->
                {
                    actionMenuTrack = null
                    val idx = playlist.tracks.indexOfFirst { it.stableKey == selectedMenuTrack.stableKey }
                    if (idx >= 0) {
                        onRemoveTrackFromPlaylist(playlist.id, playlist.name, selectedMenuTrack, idx)
                    }
                }
            },
            onDownloadOnlineTrack = selectedMenuTrack.toOnlineTrackOrNull()?.let { onlineTrack ->
                {
                    actionMenuTrack = null
                    onDownloadOnlineTrack(onlineTrack)
                }
            },
            onRemoveFromFavorites = if (selectedMenuTrack.isOnline) {
                {
                    actionMenuTrack = null
                    onToggleFavoriteTrack(selectedMenuTrack)
                }
            } else {
                null
            },
            onNavigateToFolder = {
                actionMenuTrack = null
                onNavigateToFolder(selectedMenuTrack.folderPath)
            },
            onShare = {
                actionMenuTrack = null
                shareAudioTrack(context, selectedMenuTrack.contentUri, selectedMenuTrack.title)
            },
            onHideTrack = {
                actionMenuTrack = null
                onHideTrack(selectedMenuTrack)
            },
            onShowDetails = {
                actionMenuTrack = null
                detailsTrack = selectedMenuTrack
            },
            onDismiss = { actionMenuTrack = null }
        )
    }

    val targetTrackForPlaylist = addToPlaylistTrack
    if (targetTrackForPlaylist != null) {
        AddToPlaylistSheet(
            trackTitle = targetTrackForPlaylist.title,
            trackKey = targetTrackForPlaylist.stableKey,
            playlists = uiState.playlists,
            imageLoader = imageLoader,
            onTogglePlaylist = { summary ->
                onToggleTrackInPlaylist(summary, targetTrackForPlaylist.stableKey)
            },
            onCreateNewPlaylist = {
                addToPlaylistTrack = null
                createPlaylistInitialTrackKey = targetTrackForPlaylist.stableKey
                showCreatePlaylistDialog = true
            },
            onDismiss = { addToPlaylistTrack = null }
        )
    }

    if (showCreatePlaylistDialog) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlist_create_new),
            confirmLabel = stringResource(R.string.action_create),
            onConfirm = { name ->
                val initialKey = createPlaylistInitialTrackKey
                showCreatePlaylistDialog = false
                createPlaylistInitialTrackKey = null
                onCreatePlaylist(name, initialKey)
            },
            onDismiss = {
                showCreatePlaylistDialog = false
                createPlaylistInitialTrackKey = null
            }
        )
    }

    val actionsPlaylist = playlistForActions
    if (actionsPlaylist != null) {
        PlaylistActionsSheet(
            summary = actionsPlaylist,
            onPlay = {
                playlistForActions = null
                if (actionsPlaylist.tracks.isNotEmpty()) {
                    onPlayTracks(actionsPlaylist.tracks, 0, "playlist:${actionsPlaylist.id}")
                }
            },
            onShuffle = {
                playlistForActions = null
                if (actionsPlaylist.tracks.isNotEmpty()) {
                    onPlayShuffled(actionsPlaylist.tracks, "playlist:${actionsPlaylist.id}")
                }
            },
            onRename = {
                playlistForActions = null
                playlistToRename = actionsPlaylist
            },
            onDelete = {
                playlistForActions = null
                playlistToDelete = actionsPlaylist
            },
            onDismiss = { playlistForActions = null }
        )
    }

    val renamingPlaylist = playlistToRename
    if (renamingPlaylist != null) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlist_rename_title),
            confirmLabel = stringResource(R.string.action_save),
            initialName = renamingPlaylist.name,
            onConfirm = { newName ->
                playlistToRename = null
                onRenamePlaylist(renamingPlaylist.id, newName)
            },
            onDismiss = { playlistToRename = null }
        )
    }

    val deletingPlaylist = playlistToDelete
    if (deletingPlaylist != null) {
        DeletePlaylistDialog(
            playlistName = deletingPlaylist.name,
            onConfirm = {
                playlistToDelete = null
                onDeletePlaylist(deletingPlaylist)
            },
            onDismiss = { playlistToDelete = null }
        )
    }

    val pickerPlaylist = addTracksTargetPlaylist
    if (pickerPlaylist != null) {
        AddTracksPickerSheet(
            playlistName = pickerPlaylist.name,
            existingTrackKeys = pickerPlaylist.playlist.trackKeys.toSet(),
            allTracks = uiState.visibleTracks,
            imageLoader = imageLoader,
            onAddTracks = { keys ->
                onAddTracksToPlaylist(pickerPlaylist.id, keys)
            },
            onDismiss = { addTracksTargetPlaylist = null }
        )
    }

    val selectedDetailsTrack = detailsTrack
    if (selectedDetailsTrack != null) {
        TrackDetailsSheet(
            info = TrackDetailsInfo(
                title = selectedDetailsTrack.title,
                artist = selectedDetailsTrack.artist,
                album = selectedDetailsTrack.album,
                durationMs = selectedDetailsTrack.durationMs,
                folderPath = if (selectedDetailsTrack.isOnline) {
                    stringResource(R.string.online_preview_source)
                } else {
                    selectedDetailsTrack.folderPath
                },
                sizeBytes = selectedDetailsTrack.sizeBytes
            ),
            onDismiss = { detailsTrack = null }
        )
    }
}

@Composable
private fun QuickStartCarousel(
    tracks: List<Track>,
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    onPlayAt: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.quick_start_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = SideBColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(
                items = tracks,
                key = { _, track -> "qs_${track.stableKey}" }
            ) { index, track ->
                val isCurrent = playbackState.currentTrackKey == track.stableKey
                Column(
                    modifier = Modifier
                        .width(106.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlayAt(index)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .size(106.dp)
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        TrackCoverThumb(
                            track = track,
                            imageLoader = imageLoader,
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 16.dp,
                            iconSize = 28.dp
                        )
                        if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x880B0C10)),
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedEqIndicator(
                                    isPlaying = playbackState.isPlaying,
                                    color = SideBColors.Accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(7.dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(SideBColors.Background.copy(alpha = 0.78f))
                                    .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.8f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = SideBIcons.PlayArrow,
                                    contentDescription = null,
                                    tint = SideBColors.TextPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isCurrent) SideBColors.Accent else SideBColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = SideBColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialCollectionHeader(
    title: String,
    tracks: List<Track>,
    fallbackIcon: ImageVector,
    imageLoader: ImageLoader,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val countLabel = pluralStringResource(R.plurals.tracks_count, tracks.size, tracks.size)
    val durationLabel = remember(tracks) { formatTotalCollectionDuration(tracks) }
    val subtitle = if (durationLabel.isNotEmpty()) "$countLabel · $durationLabel" else countLabel
    val canShuffle = tracks.size >= 2

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        SideBColors.Accent.copy(alpha = 0.16f),
                        SideBColors.SurfaceCard,
                        SideBColors.SurfaceCard
                    )
                )
            )
            .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlaylistArtMosaic(
                tracks = tracks,
                imageLoader = imageLoader,
                fallbackIcon = fallbackIcon,
                modifier = Modifier.size(84.dp),
                cornerRadius = 18.dp,
                accentGradient = true
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = SideBColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SideBColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(SideBColors.Accent)
                    .clickable(enabled = tracks.isNotEmpty()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPlayAll()
                    }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = SideBIcons.PlayArrow,
                    contentDescription = null,
                    tint = SideBColors.OnAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_play_all),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = SideBColors.OnAccent,
                    maxLines = 1
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(SideBColors.SurfaceElevated)
                    .border(
                        0.75.dp,
                        if (canShuffle) SideBColors.Accent.copy(alpha = 0.4f) else SideBColors.Outline,
                        CircleShape
                    )
                    .clickable(enabled = canShuffle) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onShuffle()
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = SideBIcons.Shuffle,
                    contentDescription = null,
                    tint = if (canShuffle) SideBColors.Accent else SideBColors.TextMuted,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_shuffle),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (canShuffle) SideBColors.TextPrimary else SideBColors.TextMuted,
                    maxLines = 1
                )
            }

            if (trailingAction != null) {
                trailingAction()
            }
        }
    }
}

@Composable
private fun PlaylistsOverviewContent(
    favoriteTracks: List<Track>,
    recentCount: Int,
    mostPlayedCount: Int,
    playlists: List<PlaylistSummary>,
    imageLoader: ImageLoader,
    listState: LazyListState,
    onOpenFavorites: () -> Unit,
    onShuffleFavorites: () -> Unit,
    onOpenRecentlyPlayed: () -> Unit,
    onOpenMostPlayed: () -> Unit,
    yandexImportProgressLabel: String?,
    onOpenYandexImport: () -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onOpenPlaylistMenu: (PlaylistSummary) -> Unit
) {
    val favoritesCountLabel = pluralStringResource(
        R.plurals.tracks_count,
        favoriteTracks.size,
        favoriteTracks.size
    )
    val favoritesDuration = remember(favoriteTracks) {
        formatTotalCollectionDuration(favoriteTracks)
    }
    val favoritesSubtitle = if (favoritesDuration.isNotEmpty()) {
        "$favoritesCountLabel · $favoritesDuration"
    } else {
        favoritesCountLabel
    }
    val recentCountLabel = pluralStringResource(
        R.plurals.tracks_count,
        recentCount,
        recentCount
    )
    val mostPlayedCountLabel = pluralStringResource(
        R.plurals.tracks_count,
        mostPlayedCount,
        mostPlayedCount
    )
    val playlistRows = remember(playlists) { playlists.chunked(2) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "favorites_featured_card") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                SideBColors.Accent.copy(alpha = 0.22f),
                                SideBColors.SurfaceCard
                            )
                        )
                    )
                    .border(
                        0.75.dp,
                        SideBColors.Accent.copy(alpha = 0.40f),
                        RoundedCornerShape(22.dp)
                    )
                    .clickable(onClick = onOpenFavorites)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlaylistArtMosaic(
                    tracks = favoriteTracks,
                    imageLoader = imageLoader,
                    fallbackIcon = SideBIcons.Favorite,
                    modifier = Modifier.size(62.dp),
                    cornerRadius = 16.dp,
                    accentGradient = true
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tab_favorites),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = SideBColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = favoritesSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (favoriteTracks.isNotEmpty()) {
                    IconButton(
                        onClick = onShuffleFavorites,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(SideBColors.Accent)
                    ) {
                        Icon(
                            imageVector = SideBIcons.Shuffle,
                            contentDescription = stringResource(R.string.action_shuffle),
                            tint = SideBColors.OnAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = SideBIcons.ChevronRight,
                        contentDescription = null,
                        tint = SideBColors.TextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        item(key = "history_stats_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmartCollectionCard(
                    title = stringResource(R.string.recently_played_short),
                    subtitle = recentCountLabel,
                    icon = SideBIcons.History,
                    onClick = onOpenRecentlyPlayed,
                    modifier = Modifier.weight(1f)
                )

                SmartCollectionCard(
                    title = stringResource(R.string.most_played_short),
                    subtitle = mostPlayedCountLabel,
                    icon = SideBIcons.BarChart,
                    onClick = onOpenMostPlayed,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "yandex_import_banner") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SideBColors.SurfaceCard)
                    .border(
                        0.75.dp,
                        if (yandexImportProgressLabel != null) {
                            SideBColors.Accent.copy(alpha = 0.45f)
                        } else {
                            SideBColors.Outline.copy(alpha = 0.75f)
                        },
                        RoundedCornerShape(18.dp)
                    )
                    .clickable(onClick = onOpenYandexImport)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SideBColors.AccentDim),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SideBIcons.PlaylistAdd,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.yandex_import_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SideBColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = yandexImportProgressLabel
                            ?: stringResource(R.string.yandex_import_settings_subtitle),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (yandexImportProgressLabel != null) {
                            SideBColors.Accent
                        } else {
                            SideBColors.TextSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (yandexImportProgressLabel != null) {
                    CircularProgressIndicator(
                        color = SideBColors.Accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = SideBIcons.ChevronRight,
                        contentDescription = null,
                        tint = SideBColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        item(key = "my_playlists_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.playlists_section_my),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = SideBColors.TextPrimary
                )

                Row(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(CircleShape)
                        .background(SideBColors.AccentDim)
                        .border(
                            0.75.dp,
                            SideBColors.Accent.copy(alpha = 0.42f),
                            CircleShape
                        )
                        .clickable(onClick = onCreatePlaylistClick)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.Add,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_create),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SideBColors.Accent
                    )
                }
            }
        }

        if (playlists.isEmpty()) {
            item(key = "playlists_empty_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SideBColors.SurfaceCard)
                        .border(0.75.dp, SideBColors.Outline, RoundedCornerShape(22.dp))
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.PlaylistAdd,
                        contentDescription = null,
                        tint = SideBColors.TextMuted,
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = stringResource(R.string.playlists_empty_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onCreatePlaylistClick,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SideBColors.Accent,
                            contentColor = SideBColors.OnAccent
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.playlist_create_new),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        } else {
            items(
                items = playlistRows,
                key = { row -> row.joinToString("_") { it.id } }
            ) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { summary ->
                        PlaylistGridCard(
                            summary = summary,
                            imageLoader = imageLoader,
                            onClick = { onOpenPlaylist(summary) },
                            onOpenMenu = { onOpenPlaylistMenu(summary) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistGridCard(
    summary: PlaylistSummary,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val countLabel = pluralStringResource(
        R.plurals.tracks_count,
        summary.trackCount,
        summary.trackCount
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(SideBColors.SurfaceCard)
            .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            PlaylistArtMosaic(
                tracks = summary.tracks,
                imageLoader = imageLoader,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 14.dp
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(SideBColors.Background.copy(alpha = 0.72f))
                    .clickable(onClick = onOpenMenu),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SideBIcons.MoreVert,
                    contentDescription = null,
                    tint = SideBColors.TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = summary.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = SideBColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = countLabel,
            style = MaterialTheme.typography.labelMedium,
            color = SideBColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SmartCollectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(SideBColors.SurfaceCard)
            .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.75f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SideBColors.AccentDim),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SideBColors.Accent,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = SideBColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = SideBColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HistoryStatsTracksContent(
    collectionTitle: String,
    collectionIcon: ImageVector,
    tracks: List<Track>,
    trackPlayCounts: Map<String, Int>?,
    clearActionLabel: String,
    favoriteTrackKeys: Set<String>,
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    listState: LazyListState,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onClearAction: () -> Unit,
    onPlayTrackAt: (Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onOpenTrackMenu: (Track) -> Unit
) {
    val haptic = LocalHapticFeedback.current

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item(key = "history_stats_header") {
            EditorialCollectionHeader(
                title = collectionTitle,
                tracks = tracks,
                fallbackIcon = collectionIcon,
                imageLoader = imageLoader,
                onPlayAll = onPlayAll,
                onShuffle = onShuffleAll,
                trailingAction = {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(SideBColors.SurfaceElevated)
                            .border(0.75.dp, SideBColors.Outline, CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onClearAction()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SideBIcons.DeleteOutline,
                            contentDescription = clearActionLabel,
                            tint = SideBColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        itemsIndexed(
            items = tracks,
            key = { _, track -> track.stableKey }
        ) { index, track ->
            val isFavorite = track.stableKey in favoriteTrackKeys
            val isCurrent = playbackState.currentTrackKey == track.stableKey
            val playCount = trackPlayCounts?.get(track.stableKey)
            val playsLabel = playCount?.let { pluralStringResource(R.plurals.plays_count, it, it) }

            TrackRow(
                track = track,
                isFavorite = isFavorite,
                isCurrent = isCurrent,
                isPlaying = isCurrent && playbackState.isPlaying,
                showFolderSubtitle = false,
                imageLoader = imageLoader,
                trailingBadge = playsLabel,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlayTrackAt(index)
                },
                onToggleFavorite = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleFavorite(track)
                },
                onOpenMenu = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenTrackMenu(track)
                }
            )
        }
    }
}

@Composable
private fun CustomPlaylistTracksContent(
    summary: PlaylistSummary,
    favoriteTrackKeys: Set<String>,
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    listState: LazyListState,
    isReordering: Boolean,
    onToggleReordering: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onOpenAddTracks: () -> Unit,
    onPlayTrackAt: (Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onOpenTrackMenu: (Track) -> Unit,
    onRemoveTrack: (Track, Int) -> Unit,
    onMoveTrack: (Int, Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnMoveTrack by rememberUpdatedState(onMoveTrack)

    var localTracks by remember { mutableStateOf(summary.tracks) }
    var draggedKey by remember { mutableStateOf<String?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragCurrentIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(summary.tracks, draggedKey) {
        if (draggedKey == null) {
            localTracks = summary.tracks
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(if (isReordering) 6.dp else 2.dp)
    ) {
        item(key = "playlist_quick_actions") {
            if (!isReordering) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EditorialCollectionHeader(
                        title = summary.name,
                        tracks = summary.tracks,
                        fallbackIcon = SideBIcons.PlaylistPlay,
                        imageLoader = imageLoader,
                        onPlayAll = onPlayAll,
                        onShuffle = onShuffle,
                        trailingAction = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(SideBColors.SurfaceElevated)
                                        .border(0.75.dp, SideBColors.Outline, CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onOpenAddTracks()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = SideBIcons.Add,
                                        contentDescription = stringResource(R.string.action_add_tracks),
                                        tint = SideBColors.TextPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(SideBColors.SurfaceElevated)
                                        .border(0.75.dp, SideBColors.Outline, CircleShape)
                                        .clickable(enabled = summary.tracks.size >= 2) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleReordering()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = SideBIcons.SwapVert,
                                        contentDescription = stringResource(R.string.action_reorder),
                                        tint = if (summary.tracks.size >= 2) {
                                            SideBColors.TextPrimary
                                        } else {
                                            SideBColors.TextMuted
                                        },
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
            } else {
                Column(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(SideBColors.Accent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleReordering()
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = SideBIcons.Check,
                            contentDescription = null,
                            tint = SideBColors.OnAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_done),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = SideBColors.OnAccent
                        )
                    }

                    Text(
                        text = stringResource(R.string.playlist_reorder_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.TextMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        if (!isReordering) {
            itemsIndexed(
                items = summary.tracks,
                key = { _, track -> track.stableKey }
            ) { index, track ->
                val isFavorite = track.stableKey in favoriteTrackKeys
                val isCurrent = playbackState.currentTrackKey == track.stableKey
                TrackRow(
                    track = track,
                    isFavorite = isFavorite,
                    isCurrent = isCurrent,
                    isPlaying = isCurrent && playbackState.isPlaying,
                    showFolderSubtitle = false,
                    imageLoader = imageLoader,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPlayTrackAt(index)
                    },
                    onToggleFavorite = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleFavorite(track)
                    },
                    onOpenMenu = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenTrackMenu(track)
                    }
                )
            }
        } else {
            itemsIndexed(
                items = localTracks,
                key = { _, track -> track.stableKey }
            ) { index, track ->
                val isDragging = draggedKey == track.stableKey
                val itemModifier = if (isDragging) {
                    Modifier
                        .zIndex(1f)
                        .graphicsLayer {
                            translationY = dragOffsetY
                            scaleX = 1.02f
                            scaleY = 1.02f
                        }
                } else {
                    Modifier.animateItem()
                }

                ReorderablePlaylistTrackRow(
                    track = track,
                    isDragging = isDragging,
                    imageLoader = imageLoader,
                    onRemove = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRemoveTrack(track, index)
                    },
                    modifier = itemModifier,
                    dragHandleModifier = Modifier.pointerInput(track.stableKey) {
                        detectDragGestures(
                            onDragStart = {
                                val startIdx = localTracks.indexOfFirst { it.stableKey == track.stableKey }
                                if (startIdx >= 0) {
                                    draggedKey = track.stableKey
                                    dragStartIndex = startIdx
                                    dragCurrentIndex = startIdx
                                    dragOffsetY = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (draggedKey != track.stableKey) return@detectDragGestures

                                dragOffsetY += dragAmount.y
                                val layoutInfo = listState.layoutInfo
                                val visibleItems = layoutInfo.visibleItemsInfo
                                val currentInfo = visibleItems.firstOrNull { it.key == track.stableKey }
                                    ?: return@detectDragGestures

                                val currentTop = currentInfo.offset + dragOffsetY
                                val currentBottom = currentTop + currentInfo.size
                                val currentCenter = (currentTop + currentBottom) / 2f

                                val headerCount = 1
                                val targetInfo = visibleItems.firstOrNull { candidate ->
                                    val candidateTrackIdx = candidate.index - headerCount
                                    candidate.key != track.stableKey &&
                                        candidateTrackIdx in localTracks.indices &&
                                        currentCenter >= candidate.offset &&
                                        currentCenter <= candidate.offset + candidate.size
                                }

                                if (targetInfo != null && dragCurrentIndex in localTracks.indices) {
                                    val from = dragCurrentIndex
                                    val to = targetInfo.index - headerCount
                                    if (from != to && to in localTracks.indices) {
                                        val updated = localTracks.toMutableList()
                                        val moved = updated.removeAt(from)
                                        updated.add(to, moved)
                                        localTracks = updated
                                        dragOffsetY -= (targetInfo.offset - currentInfo.offset)
                                        dragCurrentIndex = to
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }

                                val edgeThreshold = 96f
                                val scrollDelta = when {
                                    currentTop < layoutInfo.viewportStartOffset + edgeThreshold -> -14f
                                    currentBottom > layoutInfo.viewportEndOffset - edgeThreshold -> 14f
                                    else -> 0f
                                }
                                if (scrollDelta != 0f) {
                                    scope.launch { listState.scrollBy(scrollDelta) }
                                }
                            },
                            onDragEnd = {
                                val start = dragStartIndex
                                val end = dragCurrentIndex
                                draggedKey = null
                                dragStartIndex = -1
                                dragCurrentIndex = -1
                                dragOffsetY = 0f
                                if (start >= 0 && end >= 0 && start != end) {
                                    latestOnMoveTrack(start, end)
                                }
                            },
                            onDragCancel = {
                                draggedKey = null
                                dragStartIndex = -1
                                dragCurrentIndex = -1
                                dragOffsetY = 0f
                                localTracks = summary.tracks
                            }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun ReorderablePlaylistTrackRow(
    track: Track,
    isDragging: Boolean,
    imageLoader: ImageLoader,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isDragging) SideBColors.SurfaceElevated else SideBColors.SurfaceCard)
            .border(
                0.75.dp,
                if (isDragging) SideBColors.Accent else SideBColors.Outline.copy(alpha = 0.7f),
                RoundedCornerShape(14.dp)
            )
            .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(SideBColors.SurfaceElevated)
                .border(0.75.dp, SideBColors.Outline, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SideBIcons.MusicNote,
                contentDescription = null,
                tint = SideBColors.TextMuted,
                modifier = Modifier.size(19.dp)
            )
            AsyncImage(
                model = remember(track.stableKey) { TrackArtwork(track.contentUri, track.albumId) },
                contentDescription = null,
                imageLoader = imageLoader,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = SideBColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${track.artist} · ${formatDuration(track.durationMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = SideBColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(42.dp)
        ) {
            Icon(
                imageVector = SideBIcons.Close,
                contentDescription = stringResource(R.string.action_remove_from_playlist),
                tint = Color(0xFFE57373),
                modifier = Modifier.size(18.dp)
            )
        }

        Box(
            modifier = dragHandleModifier
                .size(46.dp)
                .clip(RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SideBIcons.DragHandle,
                contentDescription = null,
                tint = if (isDragging) SideBColors.Accent else SideBColors.TextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun ScanErrorBanner(
    message: String,
    onRetry: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF332022))
            .border(0.75.dp, Color(0xFF6B3A3E), RoundedCornerShape(14.dp))
            .clickable(onClick = onRetry)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFFFD0D0),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = SideBIcons.Refresh,
            contentDescription = null,
            tint = Color(0xFFFFD0D0),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun TracksListContent(
    tracks: List<Track>,
    sortOption: TrackSortOption,
    favoriteTrackKeys: Set<String>,
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    listState: LazyListState,
    showFolderSubtitle: Boolean,
    quickStartTracks: List<Track> = emptyList(),
    onPlayQuickStartAt: ((Int) -> Unit)? = null,
    editorialTitle: String? = null,
    editorialIcon: ImageVector = SideBIcons.PlaylistPlay,
    onPlayAll: (() -> Unit)? = null,
    onShuffleAll: () -> Unit,
    onOpenSort: () -> Unit,
    onPlayTrackAt: (Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onOpenTrackMenu: (Track) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val canShuffle = tracks.size >= 2
    val showFastScroller = tracks.size >= FAST_SCROLLER_THRESHOLD
    val hasQuickStart = quickStartTracks.isNotEmpty() && onPlayQuickStartAt != null
    val hasEditorialHeader = editorialTitle != null && onPlayAll != null
    val headerCount = (if (hasQuickStart) 1 else 0) + 1

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 8.dp,
                end = if (showFastScroller) 20.dp else 8.dp,
                top = 4.dp,
                bottom = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (hasQuickStart) {
                item(key = "quick_start_carousel") {
                    QuickStartCarousel(
                        tracks = quickStartTracks,
                        playbackState = playbackState,
                        imageLoader = imageLoader,
                        onPlayAt = { idx -> onPlayQuickStartAt?.invoke(idx) }
                    )
                }
            }

            if (hasEditorialHeader) {
                item(key = "editorial_collection_header") {
                    EditorialCollectionHeader(
                        title = editorialTitle.orEmpty(),
                        tracks = tracks,
                        fallbackIcon = editorialIcon,
                        imageLoader = imageLoader,
                        onPlayAll = { onPlayAll?.invoke() },
                        onShuffle = onShuffleAll,
                        trailingAction = {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(SideBColors.SurfaceElevated)
                                    .border(0.75.dp, SideBColors.Outline, CircleShape)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenSort()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = SideBIcons.SwapVert,
                                    contentDescription = stringResource(R.string.sort_sheet_title),
                                    tint = SideBColors.TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            } else {
                item(key = "quick_actions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canShuffle) SideBColors.Accent else SideBColors.SurfaceCard
                                )
                                .clickable(enabled = canShuffle) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onShuffleAll()
                                }
                                .padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = SideBIcons.Shuffle,
                                contentDescription = null,
                                tint = if (canShuffle) SideBColors.OnAccent else SideBColors.TextMuted,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = stringResource(R.string.action_shuffle),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (canShuffle) SideBColors.OnAccent else SideBColors.TextMuted,
                                maxLines = 1
                            )
                        }

                        Row(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(SideBColors.SurfaceCard)
                                .border(0.75.dp, SideBColors.Outline, CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenSort()
                                }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = SideBIcons.SwapVert,
                                contentDescription = null,
                                tint = SideBColors.Accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = sortOption.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = SideBColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = tracks,
                key = { _, track -> track.id }
            ) { index, track ->
                val isFavorite = track.stableKey in favoriteTrackKeys
                val isCurrent = playbackState.currentTrackKey == track.stableKey
                TrackRow(
                    track = track,
                    isFavorite = isFavorite,
                    isCurrent = isCurrent,
                    isPlaying = isCurrent && playbackState.isPlaying,
                    showFolderSubtitle = showFolderSubtitle,
                    imageLoader = imageLoader,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPlayTrackAt(index)
                    },
                    onToggleFavorite = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleFavorite(track)
                    },
                    onOpenMenu = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenTrackMenu(track)
                    }
                )
            }
        }

        if (showFastScroller) {
            TrackFastScroller(
                listState = listState,
                tracks = tracks,
                sortOption = sortOption,
                headerItemCount = headerCount,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun TrackFastScroller(
    listState: LazyListState,
    tracks: List<Track>,
    sortOption: TrackSortOption,
    headerItemCount: Int,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val thumbHeight = 46.dp
    val thumbHeightPx = with(density) { thumbHeight.toPx() }

    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var activeTrackIndex by remember { mutableIntStateOf(0) }

    val scrollFraction by remember(listState) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val visible = layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
            val maxFirst = (total - visible).coerceAtLeast(1)
            (listState.firstVisibleItemIndex.toFloat() / maxFirst.toFloat()).coerceIn(0f, 1f)
        }
    }

    val displayedFraction = if (isDragging) dragFraction else scrollFraction
    val availableTrackHeightPx = (containerHeightPx - thumbHeightPx).coerceAtLeast(1f)
    val thumbOffsetY = (displayedFraction * availableTrackHeightPx).roundToInt()

    fun jumpToY(yPx: Float) {
        if (tracks.isEmpty()) return
        val fraction = ((yPx - thumbHeightPx / 2f) / availableTrackHeightPx).coerceIn(0f, 1f)
        dragFraction = fraction
        val targetTrackIndex = (fraction * (tracks.size - 1))
            .roundToInt()
            .coerceIn(0, tracks.lastIndex)
        if (targetTrackIndex != activeTrackIndex) {
            activeTrackIndex = targetTrackIndex
        }
        val listIndex = if (targetTrackIndex == 0) 0 else targetTrackIndex + headerItemCount
        scope.launch {
            listState.scrollToItem(listIndex)
        }
    }

    Box(
        modifier = modifier
            .padding(vertical = 12.dp)
            .onSizeChanged { containerHeightPx = it.height.toFloat() }
    ) {
        if (isDragging && activeTrackIndex in tracks.indices) {
            val track = tracks[activeTrackIndex]
            val bubbleText = when (sortOption) {
                TrackSortOption.TITLE -> {
                    track.title.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
                }
                TrackSortOption.ARTIST -> {
                    track.artist.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "#"
                }
                TrackSortOption.DATE_ADDED -> "${activeTrackIndex + 1}"
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 36.dp)
                    .offset { IntOffset(0, thumbOffsetY) }
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SideBColors.Accent)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = bubbleText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = SideBColors.OnAccent,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(28.dp)
                .pointerInput(tracks.size, availableTrackHeightPx) {
                    detectTapGestures(
                        onPress = { offset ->
                            isDragging = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            jumpToY(offset.y)
                            tryAwaitRelease()
                            isDragging = false
                        }
                    )
                }
                .pointerInput(tracks.size, availableTrackHeightPx) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            jumpToY(offset.y)
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            jumpToY(change.position.y)
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 4.dp)
                    .offset { IntOffset(0, thumbOffsetY) }
                    .width(if (isDragging) 6.dp else 4.dp)
                    .height(thumbHeight)
                    .clip(CircleShape)
                    .background(
                        if (isDragging) {
                            SideBColors.Accent
                        } else {
                            SideBColors.TextMuted.copy(alpha = 0.55f)
                        }
                    )
            )
        }
    }
}

@Composable
private fun FoldersListContent(
    folders: List<AudioFolder>,
    whitelistConfigured: Boolean,
    listState: LazyListState,
    onOpenFolder: (AudioFolder) -> Unit,
    onOpenWhitelist: () -> Unit
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(folders, key = { it.path }) { folder ->
            val countLabel = pluralStringResource(
                R.plurals.tracks_count,
                folder.trackCount,
                folder.trackCount
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(SideBColors.SurfaceCard)
                    .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.75f), RoundedCornerShape(18.dp))
                    .clickable { onOpenFolder(folder) }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(SideBColors.AccentDim),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SideBIcons.FolderOpen,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = SideBColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = folder.path,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SideBColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = " · $countLabel",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SideBColors.TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Icon(
                    imageVector = SideBIcons.ChevronRight,
                    contentDescription = null,
                    tint = SideBColors.TextMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        item(key = "configure_whitelist_footer") {
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = onOpenWhitelist,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = CircleShape,
                border = BorderStroke(0.75.dp, SideBColors.Outline)
            ) {
                Icon(
                    imageVector = SideBIcons.Tune,
                    contentDescription = null,
                    tint = SideBColors.Accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (whitelistConfigured) {
                        "Изменить белый список папок"
                    } else {
                        "Настроить белый список папок"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = SideBColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun SearchContent(
    query: String,
    results: List<Track>,
    favoriteTrackKeys: Set<String>,
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    listState: LazyListState,
    onPlayTrackAt: (Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onOpenTrackMenu: (Track) -> Unit
) {
    val haptic = LocalHapticFeedback.current

    when {
        query.isBlank() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.Search,
                        contentDescription = null,
                        tint = SideBColors.TextMuted,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = stringResource(R.string.search_empty_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        results.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.search_no_results, query.trim()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SideBColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        else -> {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(
                    items = results,
                    key = { _, track -> track.id }
                ) { index, track ->
                    val isFavorite = track.stableKey in favoriteTrackKeys
                    val isCurrent = playbackState.currentTrackKey == track.stableKey
                    TrackRow(
                        track = track,
                        isFavorite = isFavorite,
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && playbackState.isPlaying,
                        showFolderSubtitle = true,
                        imageLoader = imageLoader,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlayTrackAt(index)
                        },
                        onToggleFavorite = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleFavorite(track)
                        },
                        onOpenMenu = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onOpenTrackMenu(track)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanningPlaceholder() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                color = SideBColors.Accent,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = stringResource(R.string.status_scanning),
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(SideBColors.SurfaceCard)
                .border(0.75.dp, SideBColors.Outline, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = SideBColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SideBColors.Accent,
                    contentColor = SideBColors.OnAccent
                )
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private const val FAST_SCROLLER_THRESHOLD = 50
