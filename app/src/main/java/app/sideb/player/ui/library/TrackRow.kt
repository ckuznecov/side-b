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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.Track
import app.sideb.player.data.TrackArtwork
import app.sideb.player.data.formatDuration
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.theme.SideBColors
import coil.ImageLoader
import coil.compose.AsyncImage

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
    onOpenMenu: () -> Unit
) {
    val containerColor = if (isCurrent) SideBColors.SurfaceElevated else SideBColors.SurfaceCard
    val borderColor = if (isCurrent) SideBColors.Accent.copy(alpha = 0.5f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onOpenMenu
            )
            .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SideBColors.SurfaceElevated)
                .border(1.dp, SideBColors.Outline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SideBIcons.MusicNote,
                contentDescription = null,
                tint = SideBColors.TextMuted,
                modifier = Modifier.size(22.dp)
            )
            if (track.isOnline) {
                if (!track.artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = track.artworkUrl,
                        contentDescription = null,
                        imageLoader = imageLoader,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                AsyncImage(
                    model = remember(track.stableKey) { TrackArtwork(track.contentUri, track.albumId) },
                    contentDescription = null,
                    imageLoader = imageLoader,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x990E0F12)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) SideBIcons.GraphicEq else SideBIcons.Pause,
                        contentDescription = null,
                        tint = SideBColors.Accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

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
                        text = " · ${formatDuration(track.durationMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (showFolderSubtitle) {
                if (track.isOnline) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = SideBIcons.Globe,
                            contentDescription = null,
                            tint = SideBColors.Accent.copy(alpha = 0.85f),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = stringResource(R.string.online_track_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = SideBColors.Accent.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = track.folderPath,
                        style = MaterialTheme.typography.labelMedium,
                        color = SideBColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = if (isFavorite) SideBIcons.Favorite else SideBIcons.FavoriteBorder,
                contentDescription = null,
                tint = if (isFavorite) SideBColors.Accent else SideBColors.TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        IconButton(
            onClick = onOpenMenu,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = SideBIcons.MoreVert,
                contentDescription = null,
                tint = SideBColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionsSheet(
    track: Track,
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
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = SideBColors.TextPrimary,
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

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = SideBColors.Outline)
            Spacer(modifier = Modifier.height(8.dp))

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
                        tint = Color(0xFFE57373),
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
                        tint = Color(0xFFE57373),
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
                    tint = Color(0xFFE57373),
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
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (tint == SideBColors.TextPrimary) SideBColors.TextSecondary else tint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = tint
        )
    }
}
