package app.sideb.player.ui.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.sideb.player.R
import app.sideb.player.data.TrackArtwork
import app.sideb.player.player.PlaybackUiState
import app.sideb.player.ui.components.SideBIcons
import app.sideb.player.ui.theme.SideBColors
import coil.ImageLoader
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class MiniPlayerDragAxis {
    NONE,
    HORIZONTAL,
    VERTICAL
}

@Composable
fun MiniPlayerBar(
    state: PlaybackUiState,
    imageLoader: ImageLoader,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onClosePlayer: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val verticalThresholdPx = with(density) { 40.dp.toPx() }
    val horizontalThresholdPx = with(density) { 56.dp.toPx() }
    val maxHorizontalShiftPx = with(density) { 64.dp.toPx() }
    val axisLockSlopPx = with(density) { 10.dp.toPx() }

    val latestHasNext by rememberUpdatedState(state.hasNext)
    val latestHasPrevious by rememberUpdatedState(state.hasPrevious)
    val latestOnSkipNext by rememberUpdatedState(onSkipNext)
    val latestOnSkipPrevious by rememberUpdatedState(onSkipPrevious)
    val latestOnOpenNowPlaying by rememberUpdatedState(onOpenNowPlaying)

    val horizontalVisualOffset = remember { Animatable(0f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(SideBColors.SurfaceElevated)
            .border(1.dp, SideBColors.Outline, RoundedCornerShape(20.dp))
            .pointerInput(Unit) {
                var axis = MiniPlayerDragAxis.NONE
                var totalX = 0f
                var totalY = 0f

                detectDragGestures(
                    onDragStart = {
                        axis = MiniPlayerDragAxis.NONE
                        totalX = 0f
                        totalY = 0f
                    },
                    onDrag = { _, dragAmount ->
                        totalX += dragAmount.x
                        totalY += dragAmount.y

                        if (axis == MiniPlayerDragAxis.NONE &&
                            (abs(totalX) > axisLockSlopPx || abs(totalY) > axisLockSlopPx)
                        ) {
                            axis = if (abs(totalX) > abs(totalY)) {
                                MiniPlayerDragAxis.HORIZONTAL
                            } else {
                                MiniPlayerDragAxis.VERTICAL
                            }
                        }

                        if (axis == MiniPlayerDragAxis.HORIZONTAL) {
                            val canDragDirection = (totalX < 0f && latestHasNext) ||
                                (totalX > 0f && latestHasPrevious)
                            val resistance = if (canDragDirection) 0.55f else 0.18f
                            val visualShift = (totalX * resistance)
                                .coerceIn(-maxHorizontalShiftPx, maxHorizontalShiftPx)
                            scope.launch { horizontalVisualOffset.snapTo(visualShift) }
                        }
                    },
                    onDragEnd = {
                        when (axis) {
                            MiniPlayerDragAxis.VERTICAL -> {
                                if (totalY < -verticalThresholdPx) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnOpenNowPlaying()
                                }
                            }
                            MiniPlayerDragAxis.HORIZONTAL -> {
                                if (totalX < -horizontalThresholdPx && latestHasNext) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnSkipNext()
                                } else if (totalX > horizontalThresholdPx && latestHasPrevious) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnSkipPrevious()
                                }
                            }
                            MiniPlayerDragAxis.NONE -> Unit
                        }
                        scope.launch {
                            horizontalVisualOffset.animateTo(
                                0f,
                                spring(stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                        axis = MiniPlayerDragAxis.NONE
                        totalX = 0f
                        totalY = 0f
                    },
                    onDragCancel = {
                        scope.launch {
                            horizontalVisualOffset.animateTo(
                                0f,
                                spring(stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                        axis = MiniPlayerDragAxis.NONE
                        totalX = 0f
                        totalY = 0f
                    }
                )
            }
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenNowPlaying()
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(SideBColors.Outline)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(state.progressFraction)
                    .fillMaxHeight()
                    .background(SideBColors.Accent)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { translationX = horizontalVisualOffset.value },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SideBColors.SurfaceCard)
                        .border(1.dp, SideBColors.Outline, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SideBIcons.MusicNote,
                        contentDescription = null,
                        tint = SideBColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    if (state.isCurrentTrackOnline) {
                        val remoteArt = state.currentArtworkUri
                        if (remoteArt != null) {
                            AsyncImage(
                                model = remoteArt,
                                contentDescription = null,
                                imageLoader = imageLoader,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        val uri = state.currentTrackUri
                        if (uri != null) {
                            AsyncImage(
                                model = remember(uri, state.currentAlbumId) {
                                    TrackArtwork(uri, state.currentAlbumId)
                                },
                                contentDescription = null,
                                imageLoader = imageLoader,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.currentTitle.ifEmpty { "Без названия" },
                        style = MaterialTheme.typography.titleMedium,
                        color = SideBColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = state.currentArtist.ifEmpty { "Неизвестный исполнитель" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SideBColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipPrevious()
                    },
                    enabled = state.hasPrevious,
                    modifier = Modifier.size(width = 36.dp, height = 44.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.SkipPrevious,
                        contentDescription = "Предыдущий трек",
                        tint = if (state.hasPrevious) SideBColors.TextPrimary else SideBColors.TextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 42.dp, height = 44.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTogglePlayPause()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(SideBColors.Accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) SideBIcons.Pause else SideBIcons.PlayArrow,
                            contentDescription = if (state.isPlaying) "Пауза" else "Воспроизвести",
                            tint = SideBColors.OnAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSkipNext()
                    },
                    enabled = state.hasNext,
                    modifier = Modifier.size(width = 36.dp, height = 44.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.SkipNext,
                        contentDescription = "Следующий трек",
                        tint = if (state.hasNext) SideBColors.TextPrimary else SideBColors.TextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClosePlayer()
                    },
                    modifier = Modifier.size(width = 34.dp, height = 44.dp)
                ) {
                    Icon(
                        imageVector = SideBIcons.Close,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = SideBColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
