package app.sideb.player.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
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
import app.sideb.player.R
import app.sideb.player.data.AudioFolder
import app.sideb.player.data.Track
import app.sideb.player.data.TrackSortOption
import app.sideb.player.player.PlaybackUiState
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.components.TrackDetailsInfo
import app.sideb.player.ui.components.TrackDetailsSheet
import app.sideb.player.ui.components.shareAudioTrack
import app.sideb.player.ui.theme.SideBColors
import coil.ImageLoader
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    onRescan: (Boolean) -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenFolder: (String) -> Unit,
    onNavigateToFolder: (String) -> Unit,
    onCloseFolder: () -> Unit,
    onSetSearchActive: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSetSortOption: (TrackSortOption) -> Unit,
    onToggleShortTracks: (Boolean) -> Unit,
    onApplyFolders: (Set<String>) -> Unit,
    onResetFolders: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onHideTrack: (Track) -> Unit,
    onPlayTracks: (List<Track>, Int, String) -> Unit,
    onPlayShuffled: (List<Track>, String) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueueEnd: (Track) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenNowPlaying: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var showFolderSheet by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var actionMenuTrack by remember { mutableStateOf<Track?>(null) }
    var detailsTrack by remember { mutableStateOf<Track?>(null) }

    val tracksListState = rememberLazyListState()
    val foldersListState = rememberLazyListState()
    val favoritesListState = rememberLazyListState()
    val openedFolderListState = rememberLazyListState()
    val searchListState = rememberLazyListState()

    LaunchedEffect(uiState.openedFolderPath) {
        if (uiState.openedFolderPath != null) {
            openedFolderListState.scrollToItem(0)
        }
    }

    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    val canHandleBack = uiState.isSearchActive ||
        (uiState.selectedTab == LibraryTab.FOLDERS && uiState.openedFolderPath != null) ||
        uiState.selectedTab != LibraryTab.TRACKS

    BackHandler(enabled = canHandleBack) {
        when {
            uiState.isSearchActive -> onSetSearchActive(false)
            uiState.selectedTab == LibraryTab.FOLDERS && uiState.openedFolderPath != null -> onCloseFolder()
            uiState.selectedTab != LibraryTab.TRACKS -> onSelectTab(LibraryTab.TRACKS)
        }
    }

    Scaffold(
        containerColor = SideBColors.Background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LibraryTopBar(
                uiState = uiState,
                onBackClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (uiState.isSearchActive) {
                        onSetSearchActive(false)
                    } else {
                        onCloseFolder()
                    }
                },
                onOpenFolderFilter = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showFolderSheet = true
                },
                onRescan = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRescan(false)
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SideBColors.Background)
            ) {
                val showMiniPlayer = playbackState.hasActiveTrack &&
                    (!uiState.isSearchActive || !isImeVisible)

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
                        },
                        onOpenSearch = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetSearchActive(true)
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
            if (scanError != null && uiState.totalTracksOnDevice > 0) {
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
                    onToggleFavorite = onToggleFavorite,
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

                        uiState.selectedTab == LibraryTab.TRACKS -> {
                            val tracksSourceId = "tracks:${uiState.sortOption.name}"
                            TracksListContent(
                                tracks = uiState.visibleTracks,
                                sortOption = uiState.sortOption,
                                favoriteTrackKeys = uiState.favoriteTrackKeys,
                                playbackState = playbackState,
                                imageLoader = imageLoader,
                                listState = tracksListState,
                                showFolderSubtitle = true,
                                onShuffleAll = { onPlayShuffled(uiState.visibleTracks, tracksSourceId) },
                                onOpenSort = { showSortSheet = true },
                                onPlayTrackAt = { index ->
                                    onPlayTracks(uiState.visibleTracks, index, tracksSourceId)
                                },
                                onToggleFavorite = onToggleFavorite,
                                onOpenTrackMenu = { actionMenuTrack = it }
                            )
                        }

                        uiState.selectedTab == LibraryTab.FOLDERS -> {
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
                                    onToggleFavorite = onToggleFavorite,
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

                        uiState.selectedTab == LibraryTab.FAVORITES -> {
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
                                    listState = favoritesListState,
                                    showFolderSubtitle = true,
                                    onShuffleAll = {
                                        onPlayShuffled(uiState.favoriteTracks, favoritesSourceId)
                                    },
                                    onOpenSort = { showSortSheet = true },
                                    onPlayTrackAt = { index ->
                                        onPlayTracks(uiState.favoriteTracks, index, favoritesSourceId)
                                    },
                                    onToggleFavorite = onToggleFavorite,
                                    onOpenTrackMenu = { actionMenuTrack = it }
                                )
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
            showShortTracks = uiState.showShortTracks,
            onToggleShortTracks = onToggleShortTracks,
            onApply = onApplyFolders,
            onResetToAll = onResetFolders,
            onDismiss = { showFolderSheet = false }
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
        TrackActionsSheet(
            track = selectedMenuTrack,
            onPlayNext = {
                actionMenuTrack = null
                onPlayNext(selectedMenuTrack)
            },
            onAddToQueueEnd = {
                actionMenuTrack = null
                onAddToQueueEnd(selectedMenuTrack)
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

    val selectedDetailsTrack = detailsTrack
    if (selectedDetailsTrack != null) {
        TrackDetailsSheet(
            info = TrackDetailsInfo(
                title = selectedDetailsTrack.title,
                artist = selectedDetailsTrack.artist,
                album = selectedDetailsTrack.album,
                durationMs = selectedDetailsTrack.durationMs,
                folderPath = selectedDetailsTrack.folderPath,
                sizeBytes = selectedDetailsTrack.sizeBytes
            ),
            onDismiss = { detailsTrack = null }
        )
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
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF332022))
            .border(1.dp, Color(0xFF6B3A3E), RoundedCornerShape(14.dp))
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
    onShuffleAll: () -> Unit,
    onOpenSort: () -> Unit,
    onPlayTrackAt: (Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenTrackMenu: (Track) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val canShuffle = tracks.size >= 2
    val showFastScroller = tracks.size >= FAST_SCROLLER_THRESHOLD

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = if (showFastScroller) 22.dp else 12.dp,
                top = 4.dp,
                bottom = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "quick_actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (canShuffle) SideBColors.AccentDim else SideBColors.SurfaceCard
                            )
                            .border(
                                1.dp,
                                if (canShuffle) {
                                    SideBColors.Accent.copy(alpha = 0.4f)
                                } else {
                                    SideBColors.Outline
                                },
                                RoundedCornerShape(14.dp)
                            )
                            .clickable(enabled = canShuffle) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onShuffleAll()
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = SideBIcons.Shuffle,
                            contentDescription = null,
                            tint = if (canShuffle) SideBColors.Accent else SideBColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_shuffle),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (canShuffle) SideBColors.Accent else SideBColors.TextMuted,
                            maxLines = 1
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SideBColors.SurfaceCard)
                            .border(1.dp, SideBColors.Outline, RoundedCornerShape(14.dp))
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
                            tint = SideBColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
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
                        onToggleFavorite(track.stableKey)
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
                headerItemCount = 1,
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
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
                    .border(1.dp, SideBColors.Outline, RoundedCornerShape(18.dp))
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
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, SideBColors.Outline)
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
    onToggleFavorite: (String) -> Unit,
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
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            onToggleFavorite(track.stableKey)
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
                .border(1.dp, SideBColors.Outline, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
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
                shape = RoundedCornerShape(16.dp),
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
