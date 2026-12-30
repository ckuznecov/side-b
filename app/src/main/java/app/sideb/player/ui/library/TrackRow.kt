package app.sideb.player.ui.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.Track
import app.sideb.player.data.formatDuration
import app.sideb.player.ui.components.AnimatedEqIndicator
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.components.TrackArtworkImage
import app.sideb.player.ui.components.TrackCoverThumb
import app.sideb.player.ui.theme.SideBColors
import app.sideb.player.ui.theme.SideBTextStyles
import coil.ImageLoader

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    isFavorite: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    showFolderSubtitle: Boolean,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenMenu: () -> Unit,
    trailingBadge: String? = null
) {
    val rowShape = RoundedCornerShape(12.dp)
    val containerColor = if (isCurrent) {
        SideBColors.SurfaceCard
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(containerColor)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onOpenMenu
            )
            .padding(start = if (isCurrent) 6.dp else 10.dp, end = 2.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isCurrent) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SideBColors.Accent)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(SideBColors.SurfaceElevated)
                .border(
                    width = 0.5.dp,
                    color = if (isCurrent) {
                        SideBColors.Accent.copy(alpha = 0.45f)
                    } else {
                        SideBColors.Outline.copy(alpha = 0.55f)
                    },
                    shape = RoundedCornerShape(9.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SideBIcons.MusicNote,
                contentDescription = null,
                tint = SideBColors.TextMuted.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
            )
            TrackArtworkImage(
                track = track,
                imageLoader = imageLoader,
                modifier = Modifier.fillMaxSize()
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB30C0C0E)),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedEqIndicator(
                        isPlaying = isPlaying,
                        color = SideBColors.Accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCurrent) SideBColors.Accent else SideBColors.TextPrimary,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.isOnline) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(SideBColors.AccentDim)
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.online_track_badge).uppercase(),
                            style = SideBTextStyles.monoMicro,
                            color = SideBColors.Accent,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SideBColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.durationMs > 0L) {
                    Text(
                        text = " · ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = formatDuration(track.durationMs),
                        style = SideBTextStyles.monoTime,
                        color = SideBColors.TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (showFolderSubtitle && !track.isOnline && track.folderPath.isNotBlank()) {
                Text(
                    text = track.folderPath,
                    style = SideBTextStyles.monoMicro,
                    color = SideBColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!trailingBadge.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(SideBColors.AccentDim)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = trailingBadge,
                    style = SideBTextStyles.monoTime,
                    fontWeight = FontWeight.SemiBold,
                    color = SideBColors.Accent,
                    maxLines = 1
                )
            }
        } else {
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (isFavorite) SideBIcons.Favorite else SideBIcons.FavoriteBorder,
                    contentDescription = null,
                    tint = if (isFavorite) SideBColors.Accent else SideBColors.TextMuted.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        IconButton(
            onClick = onOpenMenu,
            modifier = Modifier.size(38.dp)
        ) {
            Icon(
                imageVector = SideBIcons.MoreVert,
                contentDescription = null,
                tint = SideBColors.TextSecondary.copy(alpha = 0.78f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionsSheet(
    track: Track,
    imageLoader: ImageLoader? = null,
    onPlayNext: () -> Unit,
    onAddToQueueEnd: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onDownloadOnlineTrack: (() -> Unit)? = null,
    onRemoveFromFavorites: (() -> Unit)? = null,
    onNavigateToFolder: () -> Unit,
    onShare: () -> Unit,
    onHideTrack: () -> Unit,
    onShowDetails: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SideBColors.SurfaceCard,
        contentColor = SideBColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SideBColors.SurfaceRecessed)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (imageLoader != null) {
                    TrackCoverThumb(
                        track = track,
                        imageLoader = imageLoader,
                        modifier = Modifier.size(46.dp),
                        cornerRadius = 9.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SideBColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SideBColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (track.durationMs > 0L) {
                            Text(
                                text = " · ",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SideBColors.TextMuted
                            )
                            Text(
                                text = formatDuration(track.durationMs),
                                style = SideBTextStyles.monoTime,
                                color = SideBColors.TextMuted
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = SideBColors.Outline.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(6.dp))

            TrackActionRow(
                icon = SideBIcons.PlaylistPlay,
                label = stringResource(R.string.action_play_next),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPlayNext()
                }
            )
            TrackActionRow(
                icon = SideBIcons.QueueMusic,
                label = stringResource(R.string.action_add_to_queue_end),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onAddToQueueEnd()
                }
            )

            if (track.isOnline) {
                if (onDownloadOnlineTrack != null) {
                    TrackActionRow(
                        icon = SideBIcons.Download,
                        label = stringResource(R.string.online_action_download),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDownloadOnlineTrack()
                        }
                    )
                }
                TrackActionRow(
                    icon = SideBIcons.Info,
                    label = stringResource(R.string.track_details_title),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShowDetails()
                    }
                )
                if (onRemoveFromFavorites != null) {
                    TrackActionRow(
                        icon = SideBIcons.DeleteOutline,
                        label = stringResource(R.string.action_remove_from_favorites),
                        tint = SideBColors.Error,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRemoveFromFavorites()
                        }
                    )
                }
            } else {
                TrackActionRow(
                    icon = SideBIcons.PlaylistAdd,
                    label = stringResource(R.string.action_add_to_playlist),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddToPlaylist()
                    }
                )
                if (onRemoveFromPlaylist != null) {
                    TrackActionRow(
                        icon = SideBIcons.DeleteOutline,
                        label = stringResource(R.string.action_remove_from_playlist),
                        tint = SideBColors.Error,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRemoveFromPlaylist()
                        }
                    )
                }
                TrackActionRow(
                    icon = SideBIcons.FolderOpen,
                    label = stringResource(R.string.action_go_to_folder),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNavigateToFolder()
                    }
                )
                TrackActionRow(
                    icon = SideBIcons.Share,
                    label = stringResource(R.string.action_share),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShare()
                    }
                )
                TrackActionRow(
                    icon = SideBIcons.Info,
                    label = stringResource(R.string.track_details_title),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShowDetails()
                    }
                )
                TrackActionRow(
                    icon = SideBIcons.VisibilityOff,
                    label = stringResource(R.string.action_hide_track),
                    tint = SideBColors.Error,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onHideTrack()
                    }
                )
            }
        }
    }
}

@Composable
private fun TrackActionRow(
    icon: ImageVector,
    label: String,
    tint: Color = SideBColors.TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (tint == SideBColors.TextPrimary) SideBColors.TextSecondary else tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = tint
        )
    }
}
