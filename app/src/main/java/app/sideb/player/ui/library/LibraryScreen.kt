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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.data.AudioFolder
import app.sideb.player.data.Track
import app.sideb.player.data.TrackArtwork
import app.sideb.player.data.TrackSortOption
import app.sideb.player.data.createSideBImageLoader
import app.sideb.player.data.formatDuration
import app.sideb.player.player.PlaybackUiState
import app.sideb.player.ui.theme.SideBColors
import coil.ImageLoader
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    playbackState: PlaybackUiState,
    onRescan: () -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenFolder: (String) -> Unit,
    onCloseFolder: () -> Unit,
    onSetSearchActive: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSetSortOption: (TrackSortOption) -> Unit,
    onApplyFolders: (Set<String>) -> Unit,
    onResetFolders: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onPlayShuffled: (List<Track>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val imageLoader = remember(context) { createSideBImageLoader(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showFolderSheet by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }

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
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SideBColors.SurfaceElevated,
                    contentColor = SideBColors.TextPrimary,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        },
        topBar = {
            LibraryTopHeader(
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
                    onRescan()
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SideBColors.Background)
            ) {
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
                    AnimatedVisibility(
                        visible = playbackState.hasActiveTrack,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
                    ) {
                        MiniPlayerBar(
                            state = playbackState,
                            imageLoader = imageLoader,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipPrevious = onSkipPrevious,
                            onSkipNext = onSkipNext,
                            onOpenNowPlaying = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        message = "Полноэкранный плеер и очередь подключим на Этапе 5",
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            }
                        )
                    }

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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isScanning && !uiState.hasCompletedInitialScan -> {
                    ScanningPlaceholder()
                }

                uiState.totalTracksOnDevice == 0 && uiState.hasCompletedInitialScan -> {
                    EmptyLibraryCard(
                        title = "Аудиофайлы не найдены",
                        subtitle = "Скачай треки в папку Music или Download и нажми обновить.",
                        actionLabel = "Сканировать снова",
                        onAction = onRescan
                    )
                }

                uiState.visibleTracks.isEmpty() && uiState.whitelistConfigured -> {
                    EmptyLibraryCard(
                        title = "В выбранных папках пусто",
                        subtitle = "Сейчас фильтр скрывает все ${uiState.totalTracksOnDevice} треков на телефоне.",
                        actionLabel = "Выбрать папки",
                        onAction = { showFolderSheet = true }
                    )
                }

                uiState.isSearchActive -> {
                    SearchContent(
                        query = uiState.searchQuery,
                        results = uiState.searchResults,
                        favoriteTrackIds = uiState.favoriteTrackIds,
                        playbackState = playbackState,
                        imageLoader = imageLoader,
                        onPlayTrackAt = { index ->
                            onPlayTracks(uiState.searchResults, index)
                        },
                        onToggleFavorite = onToggleFavorite
                    )
                }

                uiState.selectedTab == LibraryTab.TRACKS -> {
                    TracksListContent(
                        tracks = uiState.visibleTracks,
                        sortOption = uiState.sortOption,
                        favoriteTrackIds = uiState.favoriteTrackIds,
                        playbackState = playbackState,
                        imageLoader = imageLoader,
                        showFolderSubtitle = true,
                        onShuffleAll = { onPlayShuffled(uiState.visibleTracks) },
                        onOpenSort = { showSortSheet = true },
                        onPlayTrackAt = { index -> onPlayTracks(uiState.visibleTracks, index) },
                        onToggleFavorite = onToggleFavorite
                    )
                }

                uiState.selectedTab == LibraryTab.FOLDERS -> {
                    if (uiState.openedFolderPath != null) {
                        TracksListContent(
                            tracks = uiState.openedFolderTracks,
                            sortOption = uiState.sortOption,
                            favoriteTrackIds = uiState.favoriteTrackIds,
                            playbackState = playbackState,
                            imageLoader = imageLoader,
                            showFolderSubtitle = false,
                            onShuffleAll = { onPlayShuffled(uiState.openedFolderTracks) },
                            onOpenSort = { showSortSheet = true },
                            onPlayTrackAt = { index ->
                                onPlayTracks(uiState.openedFolderTracks, index)
                            },
                            onToggleFavorite = onToggleFavorite
                        )
                    } else {
                        FoldersListContent(
                            folders = uiState.visibleFolders,
                            whitelistConfigured = uiState.whitelistConfigured,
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
                            title = "Пока без избранного",
                            subtitle = "Нажимай на сердечко рядом с любимыми треками, чтобы собрать быстрый список здесь.",
                            actionLabel = "Перейти к трекам",
                            onAction = { onSelectTab(LibraryTab.TRACKS) }
                        )
                    } else {
                        TracksListContent(
                            tracks = uiState.favoriteTracks,
                            sortOption = uiState.sortOption,
                            favoriteTrackIds = uiState.favoriteTrackIds,
                            playbackState = playbackState,
                            imageLoader = imageLoader,
                            showFolderSubtitle = true,
                            onShuffleAll = { onPlayShuffled(uiState.favoriteTracks) },
                            onOpenSort = { showSortSheet = true },
                            onPlayTrackAt = { index ->
                                onPlayTracks(uiState.favoriteTracks, index)
                            },
                            onToggleFavorite = onToggleFavorite
                        )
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
}

@Composable
private fun LibraryTopHeader(
    uiState: LibraryUiState,
    onBackClick: () -> Unit,
    onOpenFolderFilter: () -> Unit,
    onRescan: () -> Unit
) {
    val showBack = uiState.isSearchActive ||
        (uiState.selectedTab == LibraryTab.FOLDERS && uiState.openedFolderPath != null)

    val title = when {
        uiState.isSearchActive -> "Поиск"
        uiState.selectedTab == LibraryTab.FOLDERS && uiState.openedFolderName != null -> uiState.openedFolderName
        else -> "Side B"
    }

    val subtitle = when {
        uiState.isScanning -> "Обновление медиатеки…"
        uiState.isSearchActive -> {
            if (uiState.searchQuery.isBlank()) {
                "Название, исполнитель, альбом или папка"
            } else {
                "Найдено: ${pluralizeTracks(uiState.searchResults.size)}"
            }
        }
        uiState.selectedTab == LibraryTab.FOLDERS && uiState.openedFolderPath != null -> {
            "${pluralizeTracks(uiState.openedFolderTracks.size)} · ${uiState.openedFolderPath}"
        }
        uiState.selectedTab == LibraryTab.FOLDERS -> {
            val mode = if (uiState.whitelistConfigured) "белый список" else "все папки"
            "${pluralizeFolders(uiState.visibleFolders.size)} · $mode"
        }
        uiState.selectedTab == LibraryTab.FAVORITES -> {
            "Избранное · ${pluralizeTracks(uiState.favoriteTracks.size)}"
        }
        else -> {
            val folderSummary = if (uiState.whitelistConfigured) {
                pluralizeFolders(uiState.allowedFolders.size)
            } else {
                "все папки"
            }
            "${pluralizeTracks(uiState.visibleTracks.size)} · $folderSummary"
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SideBColors.Background)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBack) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SideBColors.SurfaceCard)
                        .border(1.dp, SideBColors.Outline, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        tint = SideBColors.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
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

        if (!uiState.isSearchActive) {
            Spacer(modifier = Modifier.width(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    IconButton(
                        onClick = onOpenFolderFilter,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(SideBColors.SurfaceCard)
                            .border(
                                1.dp,
                                if (uiState.whitelistConfigured) {
                                    SideBColors.Accent.copy(alpha = 0.5f)
                                } else {
                                    SideBColors.Outline
                                },
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Фильтр папок",
                            tint = if (uiState.whitelistConfigured) {
                                SideBColors.Accent
                            } else {
                                SideBColors.TextPrimary
                            },
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    if (uiState.whitelistConfigured) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(SideBColors.Accent)
                        )
                    }
                }

                IconButton(
                    onClick = onRescan,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SideBColors.SurfaceCard)
                        .border(1.dp, SideBColors.Outline, CircleShape)
                ) {
                    if (uiState.isScanning) {
                        CircularProgressIndicator(
                            color = SideBColors.Accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(17.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Обновить библиотеку",
                            tint = SideBColors.TextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TracksListContent(
    tracks: List<Track>,
    sortOption: TrackSortOption,
    favoriteTrackIds: Set<Long>,
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    showFolderSubtitle: Boolean,
    onShuffleAll: () -> Unit,
    onOpenSort: () -> Unit,
    onPlayTrackAt: (Int) -> Unit,
    onToggleFavorite: (Long) -> Unit
) {
    val haptic = LocalHapticFeedback.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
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
                        .height(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SideBColors.AccentDim)
                        .border(1.dp, SideBColors.Accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onShuffleAll()
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Перемешать",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SideBColors.Accent,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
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
                        imageVector = Icons.Rounded.SwapVert,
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
            val isFavorite = track.id in favoriteTrackIds
            val isCurrent = playbackState.currentTrackId == track.id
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
                    onToggleFavorite(track.id)
                }
            )
        }
    }
}

@Composable
private fun FoldersListContent(
    folders: List<AudioFolder>,
    whitelistConfigured: Boolean,
    onOpenFolder: (AudioFolder) -> Unit,
    onOpenWhitelist: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(folders, key = { it.path }) { folder ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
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
                        imageVector = Icons.Rounded.FolderOpen,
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
                    Text(
                        text = "${folder.path} · ${pluralizeTracks(folder.trackCount)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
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
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = SideBColors.Accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (whitelistConfigured) "Изменить белый список папок" else "Настроить белый список папок",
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
    favoriteTrackIds: Set<Long>,
    playbackState: PlaybackUiState,
    imageLoader: ImageLoader,
    onPlayTrackAt: (Int) -> Unit,
    onToggleFavorite: (Long) -> Unit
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
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = SideBColors.TextMuted,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "Начни вводить название трека или имя исполнителя",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextSecondary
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
                    text = "По запросу «${query.trim()}» ничего не найдено",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SideBColors.TextSecondary
                )
            }
        }

        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = results,
                    key = { _, track -> track.id }
                ) { index, track ->
                    val isFavorite = track.id in favoriteTrackIds
                    val isCurrent = playbackState.currentTrackId == track.id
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
                            onToggleFavorite(track.id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SideBBottomNavBar(
    selectedTab: LibraryTab,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenSearch: () -> Unit
) {
    Surface(
        color = SideBColors.SurfaceCard,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                SideBColors.Outline,
                RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            )
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BottomNavItem(
                label = LibraryTab.TRACKS.label,
                icon = Icons.Rounded.QueueMusic,
                selected = selectedTab == LibraryTab.TRACKS,
                onClick = { onSelectTab(LibraryTab.TRACKS) },
                modifier = Modifier.weight(1f)
            )

            BottomNavItem(
                label = LibraryTab.FOLDERS.label,
                icon = Icons.Rounded.Folder,
                selected = selectedTab == LibraryTab.FOLDERS,
                onClick = { onSelectTab(LibraryTab.FOLDERS) },
                modifier = Modifier.weight(1f)
            )

            BottomNavItem(
                label = LibraryTab.FAVORITES.label,
                icon = Icons.Rounded.Favorite,
                selected = selectedTab == LibraryTab.FAVORITES,
                onClick = { onSelectTab(LibraryTab.FAVORITES) },
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SideBColors.SurfaceElevated)
                    .border(1.dp, SideBColors.Outline, RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenSearch),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Поиск",
                    tint = SideBColors.TextPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor = if (selected) SideBColors.AccentDim else Color.Transparent
    val contentColor = if (selected) SideBColors.Accent else SideBColors.TextSecondary

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BottomSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    Surface(
        color = SideBColors.SurfaceCard,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                SideBColors.Outline,
                RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            )
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SideBColors.Background)
                    .border(1.dp, SideBColors.Accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = SideBColors.Accent,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Поиск по медиатеке…",
                            style = MaterialTheme.typography.titleMedium,
                            color = SideBColors.TextMuted,
                            maxLines = 1
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            color = SideBColors.TextPrimary
                        ),
                        cursorBrush = SolidColor(SideBColors.Accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { keyboardController?.hide() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }

                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Очистить",
                            tint = SideBColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SideBColors.SurfaceElevated)
                    .border(1.dp, SideBColors.Outline, RoundedCornerShape(16.dp))
                    .clickable {
                        keyboardController?.hide()
                        onClose()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Закрыть поиск",
                    tint = SideBColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortOptionsSheet(
    currentOption: TrackSortOption,
    onSelect: (TrackSortOption) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SideBColors.SurfaceCard,
        contentColor = SideBColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = "Сортировка треков",
                style = MaterialTheme.typography.headlineSmall,
                color = SideBColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = SideBColors.Outline)
            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TrackSortOption.entries.forEach { option ->
                    val isSelected = option == currentOption
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSelected) SideBColors.SurfaceElevated else SideBColors.Background)
                            .border(
                                1.dp,
                                if (isSelected) SideBColors.Accent.copy(alpha = 0.5f) else SideBColors.Outline,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(option)
                            }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = option.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) SideBColors.Accent else SideBColors.TextPrimary
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = SideBColors.Accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRow(
    track: Track,
    isFavorite: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    showFolderSubtitle: Boolean,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val containerColor = if (isCurrent) SideBColors.SurfaceElevated else SideBColors.SurfaceCard
    val borderColor = if (isCurrent) SideBColors.Accent.copy(alpha = 0.5f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SideBColors.SurfaceElevated)
                .border(1.dp, SideBColors.Outline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = SideBColors.TextMuted,
                modifier = Modifier.size(22.dp)
            )
            AsyncImage(
                model = remember(track.id) { TrackArtwork(track.contentUri, track.albumId) },
                contentDescription = null,
                imageLoader = imageLoader,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x990E0F12)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) SideBColors.Accent else SideBColors.TextPrimary,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${track.artist} · ${formatDuration(track.durationMs)}",
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showFolderSubtitle) {
                Text(
                    text = track.folderPath,
                    style = MaterialTheme.typography.labelMedium,
                    color = SideBColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFavorite) "Убрать из избранного" else "В избранное",
                tint = if (isFavorite) SideBColors.Accent else SideBColors.TextMuted,
                modifier = Modifier.size(20.dp)
            )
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
                text = "Сканируем медиатеку…",
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextSecondary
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
                color = SideBColors.TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onAction,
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

private fun pluralizeTracks(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val word = when {
        mod100 in 11..14 -> "треков"
        mod10 == 1 -> "трек"
        mod10 in 2..4 -> "трека"
        else -> "треков"
    }
    return "$count $word"
}

private fun pluralizeFolders(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val word = when {
        mod100 in 11..14 -> "папок"
        mod10 == 1 -> "папка"
        mod10 in 2..4 -> "папки"
        else -> "папок"
    }
    return "$count $word"
}
