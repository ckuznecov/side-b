package app.sideb.player.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.Track
import app.sideb.player.data.formatDuration
import app.sideb.player.player.PlaybackUiState
import app.sideb.player.ui.components.AnimatedEqIndicator
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.components.TrackArtworkImage
import app.sideb.player.ui.components.TrackCoverThumb
import app.sideb.player.ui.theme.SideBColors
import app.sideb.player.ui.theme.SideBTextStyles
import coil.ImageLoader

@Composable
fun HomeContent(
    playbackState: PlaybackUiState,
    resumeTrack: Track?,
    resumePositionMs: Long,
    fallbackTrack: Track?,
    totalLibraryTracks: Int,
    recentlyPlayedTracks: List<Track>,
    mostPlayedTracks: List<Track>,
    trackPlayCounts: Map<String, Int>,
    favoriteTrackKeys: Set<String>,
    imageLoader: ImageLoader,
    listState: LazyListState,
    onPrimaryPlayClick: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onShuffleAll: () -> Unit,
    onOpenMusicTab: () -> Unit,
    onPlayRecentAt: (Int) -> Unit,
    onOpenAllRecent: () -> Unit,
    onPlayMostPlayedAt: (Int) -> Unit,
    onOpenAllMostPlayed: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onOpenTrackMenu: (Track) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val previewRecent = remember(recentlyPlayedTracks) { recentlyPlayedTracks.take(12) }
    val previewMostPlayed = remember(mostPlayedTracks) { mostPlayedTracks.take(5) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "home_resume_deck") {
            HomeResumeDeckCard(
                playbackState = playbackState,
                resumeTrack = resumeTrack,
                resumePositionMs = resumePositionMs,
                fallbackTrack = fallbackTrack,
                canShuffle = totalLibraryTracks >= 2,
                imageLoader = imageLoader,
                onPrimaryPlayClick = onPrimaryPlayClick,
                onSkipPrevious = onSkipPrevious,
                onSkipNext = onSkipNext,
                onOpenNowPlaying = onOpenNowPlaying,
                onShuffleAll = onShuffleAll,
                onOpenMusicTab = onOpenMusicTab
            )
        }

        if (previewRecent.isNotEmpty()) {
            item(key = "home_recent_section") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeSectionHeader(
                        icon = SideBIcons.History,
                        title = stringResource(R.string.home_section_recent),
                        count = recentlyPlayedTracks.size,
                        showAllAction = recentlyPlayedTracks.size > 3,
                        onShowAll = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenAllRecent()
                        }
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(
                            items = previewRecent,
                            key = { _, track -> "home_recent_${track.stableKey}" }
                        ) { index, track ->
                            val isCurrent = playbackState.currentTrackKey == track.stableKey
                            HomeTrackTile(
                                track = track,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && playbackState.isPlaying,
                                imageLoader = imageLoader,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPlayRecentAt(index)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (previewMostPlayed.isNotEmpty()) {
            item(key = "home_most_played_header") {
                HomeSectionHeader(
                    icon = SideBIcons.BarChart,
                    title = stringResource(R.string.home_section_most_played),
                    count = mostPlayedTracks.size,
                    showAllAction = mostPlayedTracks.size > 5,
                    onShowAll = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenAllMostPlayed()
                    }
                )
            }

            itemsIndexed(
                items = previewMostPlayed,
                key = { _, track -> "home_top_${track.stableKey}" }
            ) { index, track ->
                val isFavorite = track.stableKey in favoriteTrackKeys
                val isCurrent = playbackState.currentTrackKey == track.stableKey
                val playCount = trackPlayCounts[track.stableKey]
                val playsLabel = playCount?.let {
                    pluralStringResource(R.plurals.plays_count, it, it)
                }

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
                        onPlayMostPlayedAt(index)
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

        if (previewRecent.isEmpty() && previewMostPlayed.isEmpty() && totalLibraryTracks > 0) {
            item(key = "home_discover_hint") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SideBColors.SurfaceCard)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenMusicTab()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SideBColors.AccentDim),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SideBIcons.QueueMusic,
                            contentDescription = null,
                            tint = SideBColors.Accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_action_open_music),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = SideBColors.TextPrimary
                        )
                        Text(
                            text = pluralStringResource(
                                R.plurals.tracks_count,
                                totalLibraryTracks,
                                totalLibraryTracks
                            ),
                            style = SideBTextStyles.monoTime,
                            color = SideBColors.TextSecondary
                        )
                    }
                    Icon(
                        imageVector = SideBIcons.ChevronRight,
                        contentDescription = null,
                        tint = SideBColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeResumeDeckCard(
    playbackState: PlaybackUiState,
    resumeTrack: Track?,
    resumePositionMs: Long,
    fallbackTrack: Track?,
    canShuffle: Boolean,
    imageLoader: ImageLoader,
    onPrimaryPlayClick: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onShuffleAll: () -> Unit,
    onOpenMusicTab: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val hasActive = playbackState.hasActiveTrack
    val targetTrack = if (hasActive) null else (resumeTrack ?: fallbackTrack)

    val activeTint by animateColorAsState(
        targetValue = if (hasActive && playbackState.dynamicAccentColor != null) {
            playbackState.dynamicAccentColor
        } else {
            SideBColors.Accent
        },
        animationSpec = tween(durationMillis = 420),
        label = "home_deck_tint"
    )
    val onActiveTint = remember(activeTint) {
        if (activeTint.luminance() > 0.38f) Color(0xFF140B06) else Color(0xFFF6F5F1)
    }

    val cardShape = RoundedCornerShape(20.dp)

    if (!hasActive && targetTrack == null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .clip(cardShape)
                .background(SideBColors.SurfaceCard)
                .border(0.75.dp, SideBColors.Outline.copy(alpha = 0.7f), cardShape)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SideBColors.AccentDim),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SideBIcons.MusicNote,
                    contentDescription = null,
                    tint = SideBColors.Accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = stringResource(R.string.home_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = SideBColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.home_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = SideBColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenMusicTab()
                },
                modifier = Modifier.heightIn(min = 46.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SideBColors.Accent,
                    contentColor = SideBColors.OnAccent
                )
            ) {
                Text(
                    text = stringResource(R.string.home_action_open_music),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        return
    }

    val statusText = when {
        hasActive && playbackState.isPlaying -> stringResource(R.string.home_now_playing_label)
        hasActive -> stringResource(R.string.home_paused_label)
        resumeTrack != null -> stringResource(R.string.home_continue_label)
        else -> stringResource(R.string.home_ready_label)
    }

    val displayTitle = when {
        hasActive -> playbackState.currentTitle.ifEmpty { "Без названия" }
        targetTrack != null -> targetTrack.title
        else -> ""
    }
    val displayArtist = when {
        hasActive -> playbackState.currentArtist.ifEmpty { "Неизвестный исполнитель" }
        targetTrack != null -> targetTrack.artist
        else -> ""
    }
    val displayDurationMs = when {
        hasActive -> playbackState.durationMs
        targetTrack != null -> targetTrack.durationMs
        else -> 0L
    }
    val displayPositionMs = when {
        hasActive -> playbackState.positionMs
        resumeTrack != null -> resumePositionMs.coerceIn(0L, displayDurationMs.coerceAtLeast(0L))
        else -> 0L
    }
    val progressFraction = if (displayDurationMs > 0L) {
        (displayPositionMs.toFloat() / displayDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .clip(cardShape)
            .background(SideBColors.SurfaceCard)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        activeTint.copy(alpha = 0.16f),
                        Color.Transparent
                    )
                )
            )
            .border(0.75.dp, activeTint.copy(alpha = 0.28f), cardShape)
            .clickable(enabled = hasActive) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenNowPlaying()
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (hasActive && playbackState.isPlaying) activeTint else activeTint.copy(alpha = 0.65f)
                        )
                )
                Text(
                    text = statusText,
                    style = SideBTextStyles.monoBadge,
                    color = activeTint,
                    maxLines = 1
                )
            }

            if (displayDurationMs > 0L) {
                Text(
                    text = "${formatDuration(displayPositionMs)} / ${formatDuration(displayDurationMs)}",
                    style = SideBTextStyles.monoTime,
                    color = SideBColors.TextSecondary,
                    maxLines = 1
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(SideBColors.SurfaceElevated)
                    .border(0.75.dp, activeTint.copy(alpha = 0.3f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SideBIcons.MusicNote,
                    contentDescription = null,
                    tint = SideBColors.TextMuted,
                    modifier = Modifier.size(28.dp)
                )
                if (hasActive) {
                    TrackArtworkImage(
                        isOnline = playbackState.isCurrentTrackOnline,
                        trackUri = playbackState.currentTrackUri,
                        albumId = playbackState.currentAlbumId,
                        artworkUri = playbackState.currentArtworkUri,
                        imageLoader = imageLoader,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (targetTrack != null) {
                    TrackArtworkImage(
                        track = targetTrack,
                        imageLoader = imageLoader,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = SideBColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = displayArtist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SideBColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(SideBColors.SurfaceRecessed)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progressFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(activeTint)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val primaryLabel = when {
                hasActive && playbackState.isPlaying -> stringResource(R.string.home_pause_button)
                hasActive || resumeTrack != null -> stringResource(R.string.home_continue_button)
                else -> stringResource(R.string.home_play_button)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(14.dp),
                        ambientColor = activeTint.copy(alpha = 0.35f),
                        spotColor = activeTint.copy(alpha = 0.25f)
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(activeTint)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPrimaryPlayClick()
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (hasActive && playbackState.isPlaying) {
                        SideBIcons.Pause
                    } else {
                        SideBIcons.PlayArrow
                    },
                    contentDescription = primaryLabel,
                    tint = onActiveTint,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = onActiveTint,
                    maxLines = 1
                )
            }

            if (hasActive) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipPrevious()
                    },
                    enabled = playbackState.hasPrevious,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SideBColors.SurfaceElevated)
                ) {
                    Icon(
                        imageVector = SideBIcons.SkipPrevious,
                        contentDescription = null,
                        tint = if (playbackState.hasPrevious) SideBColors.TextPrimary else SideBColors.TextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipNext()
                    },
                    enabled = playbackState.hasNext,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SideBColors.SurfaceElevated)
                ) {
                    Icon(
                        imageVector = SideBIcons.SkipNext,
                        contentDescription = null,
                        tint = if (playbackState.hasNext) SideBColors.TextPrimary else SideBColors.TextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else if (canShuffle) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onShuffleAll()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SideBColors.SurfaceElevated)
                ) {
                    Icon(
                        imageVector = SideBIcons.Shuffle,
                        contentDescription = stringResource(R.string.action_shuffle),
                        tint = SideBColors.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSectionHeader(
    icon: ImageVector,
    title: String,
    count: Int,
    showAllAction: Boolean,
    onShowAll: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SideBColors.Accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = SideBColors.TextPrimary
            )
            Text(
                text = count.toString(),
                style = SideBTextStyles.monoTime,
                color = SideBColors.TextMuted
            )
        }

        if (showAllAction) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onShowAll)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.home_show_all),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = SideBColors.Accent
                )
                Icon(
                    imageVector = SideBIcons.ChevronRight,
                    contentDescription = null,
                    tint = SideBColors.Accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeTrackTile(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    imageLoader: ImageLoader,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(114.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(114.dp)
                .clip(RoundedCornerShape(14.dp))
        ) {
            TrackCoverThumb(
                track = track,
                imageLoader = imageLoader,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 14.dp,
                iconSize = 28.dp
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x990C0C0E)),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedEqIndicator(
                        isPlaying = isPlaying,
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
                        .background(SideBColors.Background.copy(alpha = 0.80f)),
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

        Spacer(modifier = Modifier.height(7.dp))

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
