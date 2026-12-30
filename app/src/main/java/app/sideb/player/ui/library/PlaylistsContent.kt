package app.sideb.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.sideb.player.R
import app.sideb.player.data.PlaylistSummary
import app.sideb.player.data.Track
import app.sideb.player.data.formatDuration
import app.sideb.player.player.PlaybackUiState
import app.sideb.player.ui.components.PlaylistArtMosaic
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.components.TrackArtworkImage
import app.sideb.player.ui.components.formatTotalCollectionDuration
import app.sideb.player.ui.theme.SideBColors
import coil.ImageLoader
import kotlinx.coroutines.launch

@Composable
internal fun PlaylistsOverviewContent(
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
                        text = stringResource(R.string.music_import_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SideBColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = yandexImportProgressLabel
                            ?: stringResource(R.string.music_import_settings_subtitle),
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
internal fun HistoryStatsTracksContent(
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
internal fun CustomPlaylistTracksContent(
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
            TrackArtworkImage(
                track = track,
                imageLoader = imageLoader,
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
                tint = SideBColors.Error,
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
