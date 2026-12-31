package app.sideb.player.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.MusicSourceMode
import app.sideb.player.data.OnlineTrack
import app.sideb.player.data.PlaylistSummary
import app.sideb.player.data.Track
import app.sideb.player.data.TrackSortOption
import app.sideb.player.data.normalizeTrackMatchKey
import app.sideb.player.data.toOnlineTrackOrNull
import app.sideb.player.player.BuiltInEqPreset
import app.sideb.player.player.PlaybackUiState
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.components.TrackDetailsInfo
import app.sideb.player.ui.components.TrackDetailsSheet
import app.sideb.player.ui.components.shareAudioTrack
import app.sideb.player.ui.nowplaying.AudioSettingsSheet
import app.sideb.player.ui.nowplaying.EqualizerSheet
import app.sideb.player.ui.theme.SideBColors
import coil.ImageLoader
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onlineState: OnlineSearchUiState,
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    onRescan: (Boolean) -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onSelectMusicSource: (MusicSourceMode) -> Unit,
    onSelectMusicSubSection: (MusicSubSection) -> Unit,
    onCombinedSearchQueryChange: (String) -> Unit,
    onOpenHomeRecent: () -> Unit,
    onOpenHomeMostPlayed: () -> Unit,
    onCloseHomeSubScreen: () -> Unit,
    onHomePrimaryPlay: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onNavigateToFolder: (String) -> Unit,
    onCloseFolder: () -> Unit,
    onOpenFavoritesSection: () -> Unit,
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
    onOnlineSearchSubmit: (String?) -> Unit,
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
    var showSpeedSheet by rememberSaveable { mutableStateOf(false) }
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

    val homeListState = rememberLazyListState()
    val homeSubListState = rememberLazyListState()
    val tracksListState = rememberLazyListState()
    val combinedListState = rememberLazyListState()
    val favoritesListState = rememberLazyListState()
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

    LaunchedEffect(uiState.homeSubScreen) {
        if (uiState.homeSubScreen != HomeSubScreen.OVERVIEW) {
            homeSubListState.scrollToItem(0)
        }
    }

    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    val isHomeSubScreen = uiState.selectedTab == LibraryTab.HOME &&
        uiState.homeSubScreen != HomeSubScreen.OVERVIEW
    val isFolderOpened = uiState.selectedTab == LibraryTab.MUSIC && uiState.openedFolderPath != null
    val isPlaylistOpened = uiState.selectedTab == LibraryTab.MUSIC && uiState.openedPlaylistId != null
    val isMusicRoot = !uiState.isSearchActive &&
        uiState.selectedTab == LibraryTab.MUSIC &&
        !isFolderOpened &&
        !isPlaylistOpened
    val isOnlineSourceView = isMusicRoot &&
        uiState.musicSubSection == MusicSubSection.ALL &&
        uiState.musicSourceMode == MusicSourceMode.ONLINE
    val isBothSourceView = isMusicRoot &&
        uiState.musicSubSection == MusicSubSection.ALL &&
        uiState.musicSourceMode == MusicSourceMode.BOTH

    val canHandleBack = uiState.isSearchActive ||
        isReorderingPlaylist ||
        isHomeSubScreen ||
        isFolderOpened ||
        isPlaylistOpened ||
        (uiState.selectedTab == LibraryTab.MUSIC && uiState.musicSubSection != MusicSubSection.ALL) ||
        uiState.selectedTab != LibraryTab.HOME

    BackHandler(enabled = canHandleBack) {
        when {
            uiState.isSearchActive -> onSetSearchActive(false)
            isReorderingPlaylist -> isReorderingPlaylist = false
            isHomeSubScreen -> onCloseHomeSubScreen()
            isFolderOpened -> onCloseFolder()
            isPlaylistOpened -> onClosePlaylist()
            uiState.selectedTab == LibraryTab.MUSIC && uiState.musicSubSection != MusicSubSection.ALL -> {
                onSelectMusicSubSection(MusicSubSection.ALL)
            }
            uiState.selectedTab != LibraryTab.HOME -> onSelectTab(LibraryTab.HOME)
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
    val ambientAlpha = if (uiState.amoledMode) 0.10f else 0.13f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SideBColors.Background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ambientColor.copy(alpha = ambientAlpha),
                            0.55f to ambientColor.copy(alpha = ambientAlpha * 0.25f),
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
                            isHomeSubScreen -> onCloseHomeSubScreen()
                            isFolderOpened -> onCloseFolder()
                            isPlaylistOpened -> {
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
                    val hideMiniForInlineIme = (isOnlineSourceView || isBothSourceView) && isImeVisible
                    val showMiniPlayer = playbackState.hasActiveTrack &&
                        (!uiState.isSearchActive || !isImeVisible) &&
                        !hideMiniForInlineIme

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
                if (scanError != null && uiState.totalTracksOnDevice > 0 && !isOnlineSourceView) {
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
                } else {
                    if (isMusicRoot) {
                        MusicSourceSwitcher(
                            selectedSource = uiState.musicSourceMode,
                            onSelectSource = onSelectMusicSource
                        )
                        MusicSubSectionStrip(
                            selectedSection = uiState.musicSubSection,
                            includeFolders = uiState.musicSourceMode != MusicSourceMode.ONLINE,
                            allTracksCount = when (uiState.musicSourceMode) {
                                MusicSourceMode.PHONE -> uiState.visibleTracks.size
                                MusicSourceMode.BOTH -> uiState.combinedTracks.size
                                MusicSourceMode.ONLINE -> onlineState.results.size
                            },
                            favoritesCount = uiState.favoriteTracks.size,
                            playlistsCount = uiState.playlists.size,
                            foldersCount = uiState.visibleFolders.size,
                            onSelectSection = onSelectMusicSubSection
                        )
                    }

                    if (isOnlineSourceView) {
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
                            onSubmitSearch = { onOnlineSearchSubmit(null) },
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
                    } else if (isBothSourceView) {
                        val onlineSourceId = "online:${onlineState.lastSearchedQuery.trim().lowercase(Locale.ROOT)}"
                        CombinedTracksContent(
                            combinedTracks = uiState.combinedTracks,
                            sortOption = uiState.sortOption,
                            query = uiState.combinedSearchQuery,
                            onlineState = onlineState,
                            favoriteTrackKeys = uiState.favoriteTrackKeys,
                            favoriteOnlineTrackIds = uiState.favoriteOnlineTrackIds,
                            favoriteMatchKeys = uiState.favoriteMatchKeys,
                            downloadedFileNamesLower = downloadedFileNamesLower,
                            downloadedArtistTitleLower = downloadedArtistTitleLower,
                            playbackState = playbackState,
                            imageLoader = imageLoader,
                            listState = combinedListState,
                            onQueryChange = onCombinedSearchQueryChange,
                            onSubmitOnlineSearch = {
                                val q = uiState.combinedSearchQuery.trim()
                                if (q.length >= 2) {
                                    onOnlineSearchSubmit(q)
                                }
                            },
                            onShuffleCombined = {
                                onPlayShuffled(uiState.combinedTracks, "both:${uiState.sortOption.name}")
                            },
                            onOpenSort = { showSortSheet = true },
                            onPlayCombinedAt = onPlayTracks,
                            onPlayOnlineAt = { index ->
                                onPlayOnlineTracks(onlineState.results, index, onlineSourceId)
                            },
                            onToggleFavoriteTrack = onToggleFavoriteTrack,
                            onToggleOnlineFavorite = onToggleOnlineFavorite,
                            onDownloadOnlineTrack = onDownloadOnlineTrack,
                            onCancelOnlineDownload = onCancelOnlineDownload,
                            onOpenTrackMenu = { actionMenuTrack = it }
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
                            when (uiState.selectedTab) {
                                LibraryTab.HOME -> {
                                    when (uiState.homeSubScreen) {
                                        HomeSubScreen.OVERVIEW -> {
                                            if (uiState.isScanning && !uiState.hasCompletedInitialScan) {
                                                ScanningPlaceholder()
                                            } else {
                                                HomeContent(
                                                    playbackState = playbackState,
                                                    resumeTrack = uiState.resumeTrack,
                                                    resumePositionMs = uiState.resumePositionMs,
                                                    fallbackTrack = uiState.fallbackHomeTrack,
                                                    totalLibraryTracks = uiState.visibleTracks.size,
                                                    recentlyPlayedTracks = uiState.recentlyPlayedTracks,
                                                    mostPlayedTracks = uiState.mostPlayedTracks,
                                                    trackPlayCounts = uiState.trackPlayCounts,
                                                    favoriteTrackKeys = uiState.favoriteTrackKeys,
                                                    imageLoader = imageLoader,
                                                    listState = homeListState,
                                                    onPrimaryPlayClick = onHomePrimaryPlay,
                                                    onSkipPrevious = onSkipPrevious,
                                                    onSkipNext = onSkipNext,
                                                    onOpenNowPlaying = onOpenNowPlaying,
                                                    onShuffleAll = {
                                                        val pool = uiState.visibleTracks.ifEmpty { uiState.combinedTracks }
                                                        if (pool.size >= 2) {
                                                            onPlayShuffled(pool, "home_shuffle")
                                                        }
                                                    },
                                                    onOpenMusicTab = { onSelectTab(LibraryTab.MUSIC) },
                                                    onPlayRecentAt = { index ->
                                                        onPlayTracks(uiState.recentlyPlayedTracks, index, "recent")
                                                    },
                                                    onOpenAllRecent = onOpenHomeRecent,
                                                    onPlayMostPlayedAt = { index ->
                                                        onPlayTracks(uiState.mostPlayedTracks, index, "most_played")
                                                    },
                                                    onOpenAllMostPlayed = onOpenHomeMostPlayed,
                                                    onToggleFavorite = onToggleFavoriteTrack,
                                                    onOpenTrackMenu = { actionMenuTrack = it }
                                                )
                                            }
                                        }

                                        HomeSubScreen.RECENT -> {
                                            if (uiState.recentlyPlayedTracks.isEmpty()) {
                                                EmptyLibraryCard(
                                                    title = stringResource(R.string.empty_recent_title),
                                                    subtitle = stringResource(R.string.empty_recent_subtitle),
                                                    actionLabel = stringResource(R.string.home_action_open_music),
                                                    onAction = { onSelectTab(LibraryTab.MUSIC) }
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
                                                    listState = homeSubListState,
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

                                        HomeSubScreen.MOST_PLAYED -> {
                                            if (uiState.mostPlayedTracks.isEmpty()) {
                                                EmptyLibraryCard(
                                                    title = stringResource(R.string.empty_most_played_title),
                                                    subtitle = stringResource(R.string.empty_most_played_subtitle),
                                                    actionLabel = stringResource(R.string.home_action_open_music),
                                                    onAction = { onSelectTab(LibraryTab.MUSIC) }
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
                                                    listState = homeSubListState,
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
                                    }
                                }

                                LibraryTab.SETTINGS -> {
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
                                        onOpenWhitelist = { showFolderSheet = true },
                                        onToggleShortTracks = onToggleShortTracks,
                                        onRescan = { onRescan(false) },
                                        onOpenEqualizer = { showEqualizerSheet = true },
                                        onOpenPlaybackSpeed = { showSpeedSheet = true },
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

                                LibraryTab.MUSIC -> {
                                    when {
                                        isFolderOpened -> {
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
                                        }

                                        isPlaylistOpened -> {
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

                                        uiState.musicSubSection == MusicSubSection.FAVORITES -> {
                                            if (uiState.favoriteTracks.isEmpty()) {
                                                EmptyLibraryCard(
                                                    title = stringResource(R.string.empty_favorites_title),
                                                    subtitle = stringResource(R.string.empty_favorites_subtitle),
                                                    actionLabel = stringResource(R.string.action_go_to_tracks),
                                                    onAction = { onSelectMusicSubSection(MusicSubSection.ALL) }
                                                )
                                            } else {
                                                val favoritesSourceId = "favorites:${uiState.sortOption.name}"
                                                TracksListContent(
                                                    tracks = uiState.favoriteTracks,
                                                    sortOption = uiState.sortOption,
                                                    favoriteTrackKeys = uiState.favoriteTrackKeys,
                                                    playbackState = playbackState,
                                                    imageLoader = imageLoader,
                                                    listState = favoritesListState,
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

                                        uiState.musicSubSection == MusicSubSection.PLAYLISTS -> {
                                            PlaylistsOverviewContent(
                                                favoriteTracks = uiState.favoriteTracks,
                                                recentCount = uiState.recentlyPlayedTracks.size,
                                                mostPlayedCount = uiState.mostPlayedTracks.size,
                                                playlists = uiState.playlists,
                                                imageLoader = imageLoader,
                                                listState = playlistsOverviewListState,
                                                onOpenFavorites = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onOpenFavoritesSection()
                                                },
                                                onShuffleFavorites = {
                                                    if (uiState.favoriteTracks.isNotEmpty()) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onPlayShuffled(uiState.favoriteTracks, "favorites_quick")
                                                    }
                                                },
                                                onOpenRecentlyPlayed = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onOpenHomeRecent()
                                                },
                                                onOpenMostPlayed = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onOpenHomeMostPlayed()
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

                                        uiState.musicSubSection == MusicSubSection.FOLDERS -> {
                                            when {
                                                uiState.isScanning && !uiState.hasCompletedInitialScan -> {
                                                    ScanningPlaceholder()
                                                }
                                                uiState.visibleFolders.isEmpty() -> {
                                                    EmptyLibraryCard(
                                                        title = stringResource(R.string.empty_device_title),
                                                        subtitle = stringResource(R.string.empty_device_subtitle),
                                                        actionLabel = stringResource(R.string.action_rescan),
                                                        onAction = { onRescan(false) }
                                                    )
                                                }
                                                else -> {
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
                                        }

                                        else -> {
                                            // MusicSubSection.ALL + MusicSourceMode.PHONE
                                            when {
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
                                                uiState.totalTracksOnDevice == 0 && uiState.hasCompletedInitialScan -> {
                                                    EmptyLibraryCard(
                                                        title = stringResource(R.string.empty_device_title),
                                                        subtitle = stringResource(R.string.empty_device_subtitle),
                                                        actionLabel = stringResource(R.string.action_rescan),
                                                        onAction = { onRescan(false) }
                                                    )
                                                }
                                                uiState.visibleTracks.isEmpty() && uiState.whitelistConfigured -> {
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
                                                else -> {
                                                    val tracksSourceId = "tracks:${uiState.sortOption.name}"
                                                    TracksListContent(
                                                        tracks = uiState.visibleTracks,
                                                        sortOption = uiState.sortOption,
                                                        favoriteTrackKeys = uiState.favoriteTrackKeys,
                                                        playbackState = playbackState,
                                                        imageLoader = imageLoader,
                                                        listState = tracksListState,
                                                        showFolderSubtitle = false,
                                                        onShuffleAll = {
                                                            onPlayShuffled(uiState.visibleTracks, tracksSourceId)
                                                        },
                                                        onOpenSort = { showSortSheet = true },
                                                        onPlayTrackAt = { index ->
                                                            onPlayTracks(uiState.visibleTracks, index, tracksSourceId)
                                                        },
                                                        onToggleFavorite = onToggleFavoriteTrack,
                                                        onOpenTrackMenu = { actionMenuTrack = it }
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

    if (showSpeedSheet) {
        AudioSettingsSheet(
            audioSettings = playbackState.audioSettings,
            onSetPlaybackSpeed = onSetPlaybackSpeed,
            onDismiss = { showSpeedSheet = false }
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
            uiState.selectedTab == LibraryTab.MUSIC &&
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
