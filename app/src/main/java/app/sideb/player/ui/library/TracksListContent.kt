package app.sideb.player.ui.library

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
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
import app.sideb.player.ui.components.AnimatedEqIndicator
import app.sideb.player.ui.components.PlaylistArtMosaic
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.components.TrackCoverThumb
import app.sideb.player.ui.components.formatTotalCollectionDuration
import app.sideb.player.ui.theme.SideBColors
import coil.ImageLoader
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val FAST_SCROLLER_THRESHOLD = 50

@Composable
internal fun QuickStartCarousel(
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
internal fun EditorialCollectionHeader(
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
internal fun ScanErrorBanner(
    message: String,
    onRetry: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SideBColors.ErrorContainer)
            .border(0.75.dp, SideBColors.ErrorOutline, RoundedCornerShape(14.dp))
            .clickable(onClick = onRetry)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            color = SideBColors.OnErrorContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = SideBIcons.Refresh,
            contentDescription = null,
            tint = SideBColors.OnErrorContainer,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun TracksListContent(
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
internal fun FoldersListContent(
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
internal fun SearchContent(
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
internal fun ScanningPlaceholder() {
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
internal fun EmptyLibraryCard(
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
